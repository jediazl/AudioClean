package com.jesus.audioclean.player

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle as LegacyMediaStyle
import androidx.media3.session.MediaStyleNotificationHelper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import com.jesus.audioclean.AudioCleanApplication
import com.jesus.audioclean.MainActivity
import com.jesus.audioclean.R
import com.jesus.audioclean.data.model.Song
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Foreground Service de reproducción de música en segundo plano.
 *
 * - ExoPlayer + MediaSession para reconocimiento como reproductor del sistema (auriculares, pantalla bloqueada).
 * - Una única notificación MediaStyle: se actualiza con notify(id, notification) usando siempre NOTIFICATION_ID.
 * - Persistencia de cola, shuffle y repeat en SharedPreferences.
 * - START_STICKY para que Android mantenga el servicio vivo cuando sea posible.
 */
@OptIn(UnstableApi::class)
@android.annotation.SuppressLint("UnsafeOptInUsageError")
class MediaPlayerService : Service() {

    private val binder = LocalBinder()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val handler = Handler(Looper.getMainLooper())

    private var exoPlayer: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var foregroundStarted = false
    private val loudnessNormalizer = TrackLoudnessNormalizer()
    val audioFxManager: AudioFxManager by lazy { AudioFxManager(this) }
    private val notificationLargeIcon: Bitmap? by lazy { getDefaultNotificationIcon() }
    private val mediaSessionArtworkData: ByteArray? by lazy { loadDefaultArtworkData() }

    private val _playerState = MutableStateFlow(PlayerState())
    val playerState: StateFlow<PlayerState> = _playerState.asStateFlow()

    private var lastNotifiedSongPath: String? = null
    private var lastNotifiedPlaying: Boolean? = null
    private var lastCountedSongPath: String? = null
    private var lastStateSavedAtMs = 0L
    private val prefs: SharedPreferences by lazy {
        getSharedPreferences("player_state", MODE_PRIVATE)
    }

    private val positionUpdateRunnable = object : Runnable {
        override fun run() {
            updateState()
            handler.postDelayed(this, 500)
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    inner class LocalBinder : Binder() {
        fun getService(): MediaPlayerService = this@MediaPlayerService
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        initPlayer()
        restoreState()
    }

    @UnstableApi
    private fun initPlayer() {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink = DefaultAudioSink.Builder(context)
                // The normalizer operates on PCM16 samples; compressed audio is decoded by ExoPlayer.
                .setEnableFloatOutput(false)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf(loudnessNormalizer))
                .build()
        }
        exoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { player ->
                val sessionId = player.audioSessionId
                if (sessionId != C.AUDIO_SESSION_ID_UNSET) {
                    audioFxManager.attachAudioSession(sessionId)
                }
                player.addListener(object : Player.Listener {
                    override fun onAudioSessionIdChanged(audioSessionId: Int) {
                        if (audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                            audioFxManager.attachAudioSession(audioSessionId)
                        }
                    }
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED) {
                            lastCountedSongPath = null
                            updateState(forceSave = true)
                        }
                    }
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        updateState(forceSave = true)
                        if (isPlaying) {
                            countCurrentSongIfPlaying()
                            handler.post(positionUpdateRunnable)
                        } else {
                            handler.removeCallbacks(positionUpdateRunnable)
                        }
                    }
                    override fun onPlayerError(error: PlaybackException) {
                        val failed = _playerState.value.currentSong
                        _playerState.value = _playerState.value.copy(
                            playbackError = "No se pudo reproducir ${failed?.displayTitle ?: "esta canción"}: ${error.message ?: "error de reproducción"}"
                        )
                        // Salta al siguiente ítem en vez de quedarse parado en silencio.
                        val player = exoPlayer
                        if (player != null && player.nextMediaItemIndex != C.INDEX_UNSET) {
                            player.seekToNextMediaItem()
                            player.prepare()
                            player.play()
                        } else {
                            player?.pause()
                        }
                        updateState()
                    }
                })
            player.addListener(object : Player.Listener {
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    loudnessNormalizer.resetTrackGain()
                    updateState(forceSave = true)
                    countCurrentSongIfPlaying(force = true)
                }
            })
        }
        val sessionActivity = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        mediaSession = MediaSession.Builder(this, exoPlayer!!)
            .setSessionActivity(sessionActivity)
            .build()
    }

    private fun updateState(forceSave: Boolean = false) {
        val player = exoPlayer ?: return
        val playlist = _playerState.value.playlist
        val mediaIdIndex = playlist.indexOfFirst { it.path == player.currentMediaItem?.mediaId }
        val currentIndex = if (mediaIdIndex >= 0) {
            mediaIdIndex
        } else if (playlist.isNotEmpty() && player.currentMediaItemIndex in playlist.indices) {
            player.currentMediaItemIndex
        } else _playerState.value.currentIndex

        val newSong = playlist.getOrNull(currentIndex)
        _playerState.value = PlayerState(
            currentSong = newSong,
            currentPosition = player.currentPosition,
            duration = player.duration.coerceAtLeast(0),
            // Expose the user's playback intent while the decoder is buffering.
            // Treat the ended state as paused so the control returns to Play.
            isPlaying = player.playWhenReady && player.playbackState != Player.STATE_ENDED,
            shuffleMode = _playerState.value.shuffleMode,
            repeatMode = _playerState.value.repeatMode,
            playlist = playlist,
            currentIndex = currentIndex,
            playbackError = _playerState.value.playbackError
        )
        saveState(force = forceSave)
        val playing = player.playWhenReady && player.playbackState != Player.STATE_ENDED
        val songChanged = lastNotifiedSongPath != newSong?.path
        val playingChanged = lastNotifiedPlaying != playing
        if (songChanged || playingChanged) {
            lastNotifiedSongPath = newSong?.path
            lastNotifiedPlaying = playing
            updateNotification()
        }
    }

    private fun countCurrentSongIfPlaying(force: Boolean = false) {
        val player = exoPlayer ?: return
        val path = _playerState.value.currentSong?.path ?: return
        if (!player.isPlaying || (!force && lastCountedSongPath == path)) return

        lastCountedSongPath = path
        serviceScope.launch {
            (application as AudioCleanApplication).musicRepository.incrementPlayCount(path)
        }
    }

    private fun saveState(force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastStateSavedAtMs < STATE_SAVE_INTERVAL_MS) return

        val state = _playerState.value
        if (state.playlist.isEmpty()) {
            prefs.edit()
                .remove(KEY_PLAYLIST)
                .remove(KEY_QUEUE)
                .putBoolean(KEY_WAS_PLAYING, false)
                .apply()
            lastStateSavedAtMs = now
            return
        }
        prefs.edit()
            .putInt(KEY_INDEX, state.currentIndex)
            .putLong(KEY_POSITION, state.currentPosition)
            .putBoolean(KEY_WAS_PLAYING, exoPlayer?.playWhenReady ?: state.isPlaying)
            .putBoolean(KEY_SHUFFLE, state.shuffleMode)
            .putString(KEY_REPEAT, state.repeatMode.name)
            .apply()
        lastStateSavedAtMs = now
    }

    private fun restoreState() {
        val json = prefs.getString(KEY_PLAYLIST, null) ?: return
        val savedIndex = prefs.getInt(KEY_INDEX, 0)
        val restoredQueue = restoreQueue(prefs.getString(KEY_QUEUE, null), json, savedIndex)
        if (restoredQueue.isEmpty()) return
        val restoredCurrentPath = restoredQueue[savedIndex.coerceIn(0, restoredQueue.lastIndex)].path
        val songs = restoredQueue.distinctBy { it.path }
        val index = songs.indexOfFirst { it.path == restoredCurrentPath }.coerceAtLeast(0)
        val position = prefs.getLong(KEY_POSITION, 0L)
        val restoredSong = songs.getOrNull(index)
        // La posición guardada no puede superar la duración conocida del archivo.
        val safePosition = if (restoredSong != null && restoredSong.duration > 0) {
            position.coerceIn(0L, restoredSong.duration)
        } else {
            position.coerceAtLeast(0L)
        }
        val mediaItems = songs.map(::createMediaItem)
        exoPlayer?.setMediaItems(mediaItems, index.coerceIn(0, mediaItems.size - 1), 0)
        exoPlayer?.prepare()
        exoPlayer?.seekTo(safePosition)
        val shuffleMode = prefs.getBoolean(KEY_SHUFFLE, false)
        val savedRepeatMode = try {
            RepeatMode.valueOf(prefs.getString(KEY_REPEAT, RepeatMode.OFF.name) ?: RepeatMode.OFF.name)
        } catch (_: Exception) { RepeatMode.OFF }
        // Older versions could persist Repeat One together with shuffle, causing the same track
        // to restart forever after the user enabled random playback.
        val repeatMode = if (shuffleMode) RepeatMode.OFF else savedRepeatMode
        exoPlayer?.repeatMode = when (repeatMode) {
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        }
        exoPlayer?.shuffleModeEnabled = shuffleMode
        _playerState.value = _playerState.value.copy(
            playlist = songs,
            currentIndex = index,
            currentSong = songs.getOrNull(index),
            currentPosition = safePosition,
            shuffleMode = shuffleMode,
            repeatMode = repeatMode
        )
        persistQueue(songs, index)
        lastStateSavedAtMs = SystemClock.elapsedRealtime()
    }

    /** Restores full queue metadata, while accepting path-only queues saved by older versions. */
    private fun restoreQueue(queueJson: String?, pathsJson: String, savedIndex: Int): List<Song> {
        if (queueJson != null) {
            try {
                val queue = JSONArray(queueJson)
                val restored = List(queue.length()) { i ->
                    val item = queue.getJSONObject(i)
                    Song(
                        id = item.optLong("id"),
                        path = item.getString("path"),
                        title = item.optString("title"),
                        artist = item.optString("artist"),
                        album = item.optString("album"),
                        duration = item.optLong("duration"),
                        genre = item.optString("genre"),
                        folderPath = item.optString("folderPath")
                    )
                }
                if (restored.isNotEmpty()) return restored
            } catch (_: Exception) {
                // Fall back to the legacy path-only format below.
            }
        }

        val paths = try {
            val array = JSONArray(pathsJson)
            List(array.length()) { i -> array.getString(i) }
        } catch (_: Exception) {
            return emptyList()
        }
        if (paths.isEmpty()) return emptyList()

        val legacyIndex = savedIndex.coerceIn(0, paths.lastIndex)
        val legacyTitle = prefs.getString(KEY_TITLE, "") ?: ""
        val legacyArtist = prefs.getString(KEY_ARTIST, "") ?: ""
        val legacyAlbum = prefs.getString(KEY_ALBUM, "") ?: ""
        val legacyDuration = prefs.getLong(KEY_DURATION, 0L)
        return paths.mapIndexed { index, path ->
            Song(
                id = 0L,
                path = path,
                title = if (index == legacyIndex) legacyTitle else File(path).nameWithoutExtension,
                artist = if (index == legacyIndex) legacyArtist else "",
                album = if (index == legacyIndex) legacyAlbum else "",
                duration = if (index == legacyIndex) legacyDuration else 0L
            )
        }
    }

    private fun persistQueue(songs: List<Song>, currentIndex: Int) {
        val queue = JSONArray()
        songs.forEach { song ->
            queue.put(
                JSONObject()
                    .put("id", song.id)
                    .put("path", song.path)
                    .put("title", song.title)
                    .put("artist", song.artist)
                    .put("album", song.album)
                    .put("duration", song.duration)
                    .put("genre", song.genre)
                    .put("folderPath", song.folderPath)
            )
        }
        val paths = JSONArray(songs.map { it.path })
        prefs.edit()
            .putString(KEY_QUEUE, queue.toString())
            .putString(KEY_PLAYLIST, paths.toString())
            .putInt(KEY_INDEX, currentIndex)
            .apply()
    }

    fun setPlaylist(songs: List<com.jesus.audioclean.data.model.Song>, startIndex: Int = 0) {
        if (songs.isEmpty()) {
            exoPlayer?.clearMediaItems()
            _playerState.value = _playerState.value.copy(
                currentSong = null,
                currentPosition = 0L,
                duration = 0L,
                playlist = emptyList(),
                currentIndex = -1
            )
            saveState(force = true)
            return
        }
        val requestedPath = songs[startIndex.coerceIn(0, songs.lastIndex)].path
        val uniqueSongs = songs.distinctBy { it.path }
        val safeStartIndex = uniqueSongs.indexOfFirst { it.path == requestedPath }.coerceAtLeast(0)
        lastCountedSongPath = null
        loudnessNormalizer.resetTrackGain()
        val mediaItems = uniqueSongs.map(::createMediaItem)
        exoPlayer?.apply {
            shuffleModeEnabled = _playerState.value.shuffleMode
            setMediaItems(mediaItems, safeStartIndex, 0)
            prepare()
        }
        _playerState.value = _playerState.value.copy(
            playlist = uniqueSongs,
            currentIndex = safeStartIndex,
            currentSong = uniqueSongs[safeStartIndex]
        )
        persistQueue(uniqueSongs, safeStartIndex)
        saveState(force = true)
    }

    fun play(song: com.jesus.audioclean.data.model.Song, playlist: List<com.jesus.audioclean.data.model.Song>) {
        if (playlist.isEmpty()) return
        val index = playlist.indexOfFirst { it.path == song.path }.coerceAtLeast(0)
        setPlaylist(playlist, index)
        play()
        countCurrentSongIfPlaying()
    }

    private fun createMediaItem(song: Song): MediaItem {
        val metadata = MediaMetadata.Builder().apply {
            if (song.title.isNotBlank()) setTitle(song.title)
            if (song.artist.isNotBlank()) setArtist(song.artist)
            if (song.album.isNotBlank()) setAlbumTitle(song.album)
            mediaSessionArtworkData?.let { artwork ->
                setArtworkData(artwork, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            }
        }.build()
        return MediaItem.Builder()
            // En Android 10+ la ruta puede ser una URI de contenido (DATA null).
            .setUri(if (song.path.startsWith("content://")) Uri.parse(song.path) else Uri.fromFile(File(song.path)))
            .setMediaId(song.path)
            .setMediaMetadata(metadata)
            .build()
    }

    fun removeSongFromPlaylist(path: String) {
        val state = _playerState.value
        val indexToRemove = state.playlist.indexOfFirst { it.path == path }
        if (indexToRemove < 0) return

        val remaining = state.playlist.toMutableList().apply { removeAt(indexToRemove) }
        val player = exoPlayer
        if (remaining.isEmpty()) {
            player?.clearMediaItems()
            player?.pause()
            lastCountedSongPath = null
            _playerState.value = state.copy(
                currentSong = null,
                currentPosition = 0L,
                duration = 0L,
                playlist = emptyList(),
                currentIndex = -1
            )
            saveState(force = true)
            updateNotification()
            return
        }

        // Update the model before ExoPlayer emits its timeline change so the UI and saved
        // queue never retain the deleted item.
        _playerState.value = state.copy(playlist = remaining)
        player?.removeMediaItem(indexToRemove)
        val currentPath = player?.currentMediaItem?.mediaId
        val currentIndex = remaining.indexOfFirst { it.path == currentPath }
            .takeIf { it >= 0 }
            ?: (player?.currentMediaItemIndex ?: 0).coerceIn(0, remaining.lastIndex)
        _playerState.value = _playerState.value.copy(
            playlist = remaining,
            currentSong = remaining.getOrNull(currentIndex),
            currentIndex = currentIndex,
            currentPosition = player?.currentPosition ?: 0L,
            duration = player?.duration?.coerceAtLeast(0L) ?: 0L
        )
        persistQueue(remaining, currentIndex)
        updateState(forceSave = true)
    }

    /** Limpia el error de reproducción después de mostrarlo en la UI. */
    fun clearPlaybackError() {
        _playerState.value = _playerState.value.copy(playbackError = null)
    }

    fun playShuffled(songs: List<Song>) {
        val uniqueSongs = songs.distinctBy { it.path }
        if (uniqueSongs.isEmpty()) return
        setRepeatMode(RepeatMode.OFF)
        setShuffleMode(true)
        setPlaylist(uniqueSongs, uniqueSongs.indices.random())
        play()
    }

    fun play() {
        exoPlayer?.let { player ->
            if (player.playbackState == Player.STATE_ENDED && player.currentMediaItemIndex != C.INDEX_UNSET) {
                player.seekTo(player.currentMediaItemIndex, 0L)
            }
            player.play()
        }
        updateState(forceSave = true)
    }

    fun pause() {
        exoPlayer?.pause()
        updateState(forceSave = true)
    }

    fun togglePlayPause() {
        exoPlayer?.let {
            if (it.playWhenReady && it.playbackState != Player.STATE_ENDED) pause() else play()
        }
    }

    fun playNext() {
        val state = _playerState.value
        if (state.playlist.isEmpty()) return

        val player = exoPlayer ?: return
        when {
            player.nextMediaItemIndex != C.INDEX_UNSET -> player.seekToNextMediaItem()
            state.repeatMode == RepeatMode.ALL -> player.seekTo(0, 0)
            else -> return
        }
        play()
    }

    fun playPrevious() {
        val state = _playerState.value
        if (state.currentPosition > 3000) {
            exoPlayer?.seekTo(0)
        } else if (state.playlist.isNotEmpty()) {
            val player = exoPlayer ?: return
            when {
                player.previousMediaItemIndex != C.INDEX_UNSET -> player.seekToPreviousMediaItem()
                state.repeatMode == RepeatMode.ALL -> player.seekTo(state.playlist.lastIndex, 0)
            }
        }
        play()
    }

    fun seekTo(positionMs: Long) {
        exoPlayer?.seekTo(positionMs)
        updateState(forceSave = true)
    }

    fun seekToProgress(progress: Float) {
        val duration = exoPlayer?.duration ?: 0
        if (duration > 0) {
            seekTo((progress * duration).toLong())
        }
    }

    fun setShuffleMode(enabled: Boolean) {
        if (enabled && _playerState.value.repeatMode != RepeatMode.OFF) {
            setRepeatMode(RepeatMode.OFF)
        }
        _playerState.value = _playerState.value.copy(shuffleMode = enabled)
        exoPlayer?.shuffleModeEnabled = enabled
        updateState(forceSave = true)
    }

    fun setRepeatMode(mode: RepeatMode) {
        _playerState.value = _playerState.value.copy(repeatMode = mode)
        exoPlayer?.repeatMode = when (mode) {
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        }
        updateState(forceSave = true)
    }

    fun cycleRepeatMode(): RepeatMode {
        val next = _playerState.value.repeatMode.next()
        setRepeatMode(next)
        return next
    }

    /** Promotes a bound-only restored player before it starts audio in the background. */
    fun ensureForeground() {
        if (foregroundStarted) return
        startForeground(NOTIFICATION_ID, createNotification())
        foregroundStarted = true
    }

    fun needsForegroundPromotion(): Boolean = !foregroundStarted

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Reproducción de música",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
                setBypassDnd(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun loadDefaultArtworkData(): ByteArray? {
        val bitmap = BitmapFactory.decodeResource(resources, R.drawable.audio_clean_icon) ?: return null
        return try {
            ByteArrayOutputStream().use { output ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                output.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun getDefaultNotificationIcon(): Bitmap? = try {
        BitmapFactory.decodeResource(resources, R.drawable.audio_clean_icon)?.let {
            Bitmap.createScaledBitmap(it, 256, 256, true)
        }
    } catch (_: Exception) { null }

    private fun createNotification(): android.app.Notification {
        val state = _playerState.value
        val song = state.currentSong

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingOpen = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevIntent = createActionIntent(ACTION_PREVIOUS)
        val playPauseIntent = createActionIntent(ACTION_PLAY_PAUSE)
        val nextIntent = createActionIntent(ACTION_NEXT)

        val largeIcon = notificationLargeIcon

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(song?.displayTitle ?: "AudioClean")
            .setContentText(song?.displayArtist ?: "Sin reproducción")
            .setSmallIcon(R.drawable.ic_music_note)
            .setLargeIcon(largeIcon)
            .setContentIntent(pendingOpen)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setVibrate(null)
            .setSound(null)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(R.drawable.ic_skip_previous, "Anterior", prevIntent)
            .addAction(
                if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                if (state.isPlaying) "Pausar" else "Reproducir",
                playPauseIntent
            )
            .addAction(R.drawable.ic_skip_next, "Siguiente", nextIntent)
            .setOngoing(true)
            .setStyle(
                mediaSession?.let { session ->
                    MediaStyleNotificationHelper.MediaStyle(session)
                        .setShowActionsInCompactView(0, 1, 2)
                } ?: LegacyMediaStyle().setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    private fun createActionIntent(action: String): PendingIntent {
        val intent = Intent(this, MediaPlayerService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForeground()
        if (intent == null && prefs.getBoolean(KEY_WAS_PLAYING, false) &&
            _playerState.value.playlist.isNotEmpty()
        ) {
            exoPlayer?.play()
        }
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> togglePlayPause()
            ACTION_PREVIOUS -> playPrevious()
            ACTION_NEXT -> playNext()
        }
        return Service.START_STICKY
    }

    private fun updateNotification() {
        val notification = createNotification()
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        handler.removeCallbacks(positionUpdateRunnable)
        serviceScope.cancel()
        audioFxManager.release()
        getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        exoPlayer = null
        foregroundStarted = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "music_playback"
        const val NOTIFICATION_ID = 1001
        const val ACTION_PLAY_PAUSE = "com.jesus.audioclean.PLAY_PAUSE"
        const val ACTION_PREVIOUS = "com.jesus.audioclean.PREVIOUS"
        const val ACTION_NEXT = "com.jesus.audioclean.NEXT"
        private const val KEY_PLAYLIST = "playlist_paths"
        private const val KEY_QUEUE = "playlist_metadata"
        private const val KEY_INDEX = "current_index"
        private const val KEY_POSITION = "position_ms"
        private const val KEY_WAS_PLAYING = "was_playing"
        private const val KEY_TITLE = "title"
        private const val KEY_ARTIST = "artist"
        private const val KEY_ALBUM = "album"
        private const val KEY_DURATION = "duration_ms"
        private const val KEY_SHUFFLE = "shuffle_mode"
        private const val KEY_REPEAT = "repeat_mode"
        private const val STATE_SAVE_INTERVAL_MS = 5_000L
    }
}
