package com.jesus.audioclean.player

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.core.content.ContextCompat
import com.jesus.audioclean.AudioCleanApplication
import com.jesus.audioclean.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job

/**
 * ViewModel para el estado del reproductor y efectos de audio (Ecualizador, Loudness, Bass Boost).
 * Se conecta al MediaPlayerService y expone el estado.
 */
class PlayerViewModel(
    private val application: AudioCleanApplication
) : ViewModel() {

    private val _playerState = MutableStateFlow<PlayerState?>(null)
    val playerState: StateFlow<PlayerState?> = _playerState.asStateFlow()

    private val _fxState = MutableStateFlow<AudioFxState?>(null)
    val fxState: StateFlow<AudioFxState?> = _fxState.asStateFlow()

    // El servicio es un Context, pero solo se guarda mientras la actividad
    // está vinculada y se limpia en unbindService(), así que no sobrevive
    // al ciclo de vida de la actividad: no hay fuga real.
    @SuppressLint("StaticFieldLeak")
    private var service: MediaPlayerService? = null
    private var bound = false
    private var stateCollection: Job? = null
    private var fxCollection: Job? = null
    private val pendingCommands = ArrayDeque<(MediaPlayerService) -> Unit>()

    companion object {
        /** Tope de comandos en espera: si el servicio no conecta, no crece sin límite. */
        private const val MAX_PENDING_COMMANDS = 20
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val localBinder = binder as? MediaPlayerService.LocalBinder
            val connectedService = localBinder?.getService() ?: return
            service = connectedService

            stateCollection?.cancel()
            stateCollection = viewModelScope.launch {
                connectedService.playerState.collect { state ->
                    _playerState.value = state
                }
            }

            fxCollection?.cancel()
            fxCollection = viewModelScope.launch {
                connectedService.audioFxManager.fxState.collect { fx ->
                    _fxState.value = fx
                }
            }

            while (pendingCommands.isNotEmpty()) {
                pendingCommands.removeFirst().invoke(connectedService)
            }
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            stateCollection?.cancel()
            stateCollection = null
            fxCollection?.cancel()
            fxCollection = null
            service = null
        }
    }

    fun bindService(context: Context) {
        if (bound) return
        val intent = Intent(context, MediaPlayerService::class.java)
        val appContext = context.applicationContext
        bound = appContext.bindService(intent, connection, Context.BIND_AUTO_CREATE)
    }

    fun unbindService(context: Context) {
        if (bound) {
            // Se desvincula con el mismo contexto de aplicación que se usó
            // al vincular (guardar el Context en el ViewModel hacía que
            // lint lo marcara como posible fuga).
            context.applicationContext.unbindService(connection)
            bound = false
            stateCollection?.cancel()
            stateCollection = null
            fxCollection?.cancel()
            fxCollection = null
            service = null
        }
    }

    fun play(song: Song, playlist: List<Song>) {
        ensureServiceStarted(application)
        dispatch { it.play(song, playlist) }
    }

    fun playShuffled(songs: List<Song>) {
        if (songs.isEmpty()) return
        ensureServiceStarted(application)
        dispatch { it.playShuffled(songs) }
    }

    fun togglePlayPause() {
        ensureServiceStarted(application)
        dispatch { it.togglePlayPause() }
    }

    fun playNext() {
        ensureServiceStarted(application)
        dispatch { it.playNext() }
    }

    fun playPrevious() {
        ensureServiceStarted(application)
        dispatch { it.playPrevious() }
    }

    fun removeSongFromPlaylist(path: String) {
        dispatch { it.removeSongFromPlaylist(path) }
    }

    fun seekTo(progress: Float) = dispatch { it.seekToProgress(progress) }

    fun setShuffleMode(enabled: Boolean) = dispatch { it.setShuffleMode(enabled) }

    fun cycleRepeatMode() = dispatch { it.cycleRepeatMode() }

    // Control de Efectos de Audio y Ecualizador
    fun setAudioPreset(preset: AudioPreset) = dispatch { it.audioFxManager.setPreset(preset) }

    fun setLoudnessGain(gainMb: Int) = dispatch { it.audioFxManager.setLoudnessGain(gainMb) }

    fun setBassBoostStrength(strength: Int) = dispatch { it.audioFxManager.setBassBoostStrength(strength) }

    fun setLoudnessEnabled(enabled: Boolean) = dispatch { it.audioFxManager.setLoudnessEnabled(enabled) }

    fun setBassBoostEnabled(enabled: Boolean) = dispatch { it.audioFxManager.setBassBoostEnabled(enabled) }

    private fun ensureServiceStarted(context: Context) {
        val connectedService = service
        if (connectedService == null) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, MediaPlayerService::class.java)
            )
        } else if (connectedService.needsForegroundPromotion()) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, MediaPlayerService::class.java)
            )
        }
        bindService(context)
    }

    fun startServiceIfNeeded(context: Context) {
        if (service == null && _playerState.value?.currentSong != null) {
            ensureServiceStarted(context)
        }
    }

    fun clearPlaybackError() = dispatch { it.clearPlaybackError() }

    private fun dispatch(command: (MediaPlayerService) -> Unit) {
        val connectedService = service
        if (connectedService != null) command(connectedService)
        else {
            if (pendingCommands.size >= MAX_PENDING_COMMANDS) pendingCommands.removeFirst()
            pendingCommands.addLast(command)
            if (_playerState.value?.currentSong != null) ensureServiceStarted(application)
            else if (!bound) bindService(application)
        }
    }

    class Factory(
        private val application: AudioCleanApplication
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlayerViewModel(application) as T
        }
    }
}
