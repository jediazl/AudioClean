package com.jesus.audioclean.data.repository

import android.content.Context
import com.jesus.audioclean.data.local.AppDatabase
import com.jesus.audioclean.data.local.entity.SongMetadataEntity
import com.jesus.audioclean.data.model.AlbumWithSongs
import com.jesus.audioclean.data.model.FolderWithSongs
import com.jesus.audioclean.data.model.Song
import com.jesus.audioclean.data.model.SongWithMetadata
import com.jesus.audioclean.data.model.SortOrder
import com.jesus.audioclean.data.scanner.MusicScanner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Repositorio central para datos de música.
 * Coordina el escáner, la base de datos y la lógica de ordenamiento.
 */
class MusicRepository(context: Context) {

    private val database = AppDatabase.getInstance(context)
    private val metadataDao = database.songMetadataDao()
    private val scanner = MusicScanner(context)

    private val _allSongs = MutableStateFlow<List<Song>>(emptyList())
    private val _sortOrder = MutableStateFlow(SortOrder.TITLE_ASC)

    /**
     * Escanea las canciones del dispositivo.
     */
    suspend fun scanSongs(): Result<List<Song>> = runCatching {
        val songs = scanner.scanSongs()
        ensureMetadataForSongs(songs)
        _allSongs.value = songs
        songs
    }

    /**
     * Flujo de canciones con metadatos, ordenadas según la preferencia actual.
     */
    fun getSongsWithMetadataFlow(): Flow<List<SongWithMetadata>> {
        return combine(
            _allSongs,
            _sortOrder,
            metadataDao.getAllFlow()
        ) { songs, sortOrder, metadataList ->
            val metadataMap = metadataList.associateBy { it.path }
            val songsWithMeta = songs.map { song ->
                val meta = metadataMap[song.path] ?: SongMetadataEntity(path = song.path)
                SongWithMetadata(
                    song = song.copy(genre = meta.genreOverride ?: song.genre),
                    isFavorite = meta.isFavorite,
                    playCount = meta.playCount
                )
            }
            when (sortOrder) {
                SortOrder.TITLE_ASC -> songsWithMeta.sortedBy { it.song.displayTitle.lowercase() }
                SortOrder.PLAY_COUNT_DESC -> songsWithMeta.sortedByDescending { it.playCount }
            }
        }
    }

    fun setSortOrder(order: SortOrder) {
        _sortOrder.value = order
    }

    fun getSortOrder(): SortOrder = _sortOrder.value

    fun getAllSongs(): List<Song> = _allSongs.value

    suspend fun toggleFavorite(path: String) {
        val current = metadataDao.getByPath(path)
        if (current != null) {
            metadataDao.setFavorite(path, !current.isFavorite)
        } else {
            metadataDao.insertOrUpdate(
                SongMetadataEntity(path = path, isFavorite = true)
            )
        }
    }

    suspend fun isFavorite(path: String): Boolean {
        return metadataDao.getByPath(path)?.isFavorite ?: false
    }

    suspend fun incrementPlayCount(path: String) {
        val current = metadataDao.getByPath(path)
        if (current != null) {
            metadataDao.incrementPlayCount(path)
        } else {
            metadataDao.insertOrUpdate(
                SongMetadataEntity(path = path, playCount = 1)
            )
        }
    }

    suspend fun getPlayCount(path: String): Int {
        return metadataDao.getPlayCount(path) ?: 0
    }

    private suspend fun ensureMetadataForSongs(songs: List<Song>) {
        songs.forEach { song ->
            if (metadataDao.getByPath(song.path) == null) {
                metadataDao.insert(SongMetadataEntity(path = song.path))
            }
        }
    }

    /** Convierte una lista de canciones a SongWithMetadata usando la BD. */
    private suspend fun songsToWithMetadata(songs: List<Song>): List<SongWithMetadata> {
        if (songs.isEmpty()) return emptyList()
        val paths = songs.map { it.path }
        val metadataList = metadataDao.getByPaths(paths)
        val metadataMap = metadataList.associateBy { it.path }
        return songs.map { song ->
            val meta = metadataMap[song.path] ?: SongMetadataEntity(path = song.path)
            SongWithMetadata(
                song = song.copy(genre = meta.genreOverride ?: song.genre),
                isFavorite = meta.isFavorite,
                playCount = meta.playCount
            )
        }
    }

    suspend fun removeSongMetadata(path: String) {
        metadataDao.deleteByPath(path)
    }

    suspend fun setSongGenre(path: String, genre: String) {
        val existing = metadataDao.getByPath(path)
        metadataDao.insertOrUpdate(
            (existing ?: SongMetadataEntity(path = path)).copy(genreOverride = genre)
        )
    }

    /** Carpetas agrupadas por folderPath (DATA/RELATIVE_PATH). */
    fun getFoldersFlow(): Flow<List<FolderWithSongs>> = getSongsWithMetadataFlow().map { list ->
        list.groupBy { it.song.folderPath.ifBlank { "/" } }
            .map { (path, songs) -> FolderWithSongs(path, songs) }
            .sortedBy { it.displayName.lowercase() }
    }

    /** Álbumes agrupados por álbum+artista. */
    fun getAlbumsFlow(): Flow<List<AlbumWithSongs>> = getSongsWithMetadataFlow().map { list ->
        list.groupBy { "${it.song.album}|${it.song.artist}" }
            .map { (_, songs) ->
                val first = songs.first().song
                AlbumWithSongs(
                    albumKey = "${first.album}|${first.artist}",
                    albumTitle = first.displayAlbum,
                    artist = first.displayArtist,
                    songs = songs
                )
            }
            .sortedBy { it.albumTitle.lowercase() }
    }
}
