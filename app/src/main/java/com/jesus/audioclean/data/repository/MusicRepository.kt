package com.jesus.audioclean.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.room.withTransaction
import com.jesus.audioclean.data.local.AppDatabase
import com.jesus.audioclean.data.local.entity.SongMetadataEntity
import com.jesus.audioclean.data.model.FolderWithSongs
import com.jesus.audioclean.data.model.Song
import com.jesus.audioclean.data.model.SongWithMetadata
import com.jesus.audioclean.data.model.SortOrder
import com.jesus.audioclean.data.scanner.MusicScanner
import com.jesus.audioclean.data.util.GenreNormalizer
import com.jesus.audioclean.data.util.SongSorting
import com.jesus.audioclean.data.util.TitleNormalizer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.Locale

/**
 * Repositorio central para datos de música.
 * Coordina el escáner, la base de datos y la lógica de ordenamiento.
 */
class MusicRepository(context: Context) {

    private val database = AppDatabase.getInstance(context)
    private val metadataDao = database.songMetadataDao()
    private val scanner = MusicScanner(context)

    // La preferencia de orden se guarda en SharedPreferences (local, sin
    // red): es un solo valor y no justifica una tabla ni DataStore.
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _allSongs = MutableStateFlow<List<Song>>(emptyList())
    private val _sortOrder = MutableStateFlow(readSavedSortOrder())
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    private fun readSavedSortOrder(): SortOrder =
        SortOrder.fromNameOrDefault(prefs.getString(KEY_SORT_ORDER, null))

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
     * Aplica los overrides locales (título y género) sobre los datos del archivo.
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
                    song = song.copy(
                        title = meta.titleOverride ?: song.title,
                        genre = meta.genreOverride ?: song.genre
                    ),
                    isFavorite = meta.isFavorite,
                    playCount = meta.playCount
                )
            }
            SongSorting.sortSongs(songsWithMeta, sortOrder)
        }
    }

    fun setSortOrder(order: SortOrder) {
        _sortOrder.value = order
        prefs.edit { putString(KEY_SORT_ORDER, order.name) }
    }

    fun getSortOrder(): SortOrder = _sortOrder.value

    companion object {
        private const val PREFS_NAME = "audioclean_prefs"
        private const val KEY_SORT_ORDER = "sort_order"
    }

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

    /**
     * Crea en una sola transacción los metadatos que falten y borra los
     * huérfanos (archivos eliminados fuera de la app). No se limpia nada
     * cuando el escaneo sale vacío: podría ser un error transitorio y
     * borraría favoritos y contadores sin motivo.
     */
    private suspend fun ensureMetadataForSongs(songs: List<Song>) {
        if (songs.isEmpty()) return
        val paths = songs.map { it.path }
        database.withTransaction {
            metadataDao.insertAll(paths.map { SongMetadataEntity(path = it) })
            metadataDao.deleteNotIn(paths)
        }
    }

    suspend fun removeSongMetadata(path: String) {
        metadataDao.deleteByPath(path)
    }

    /**
     * Guarda un título personalizado (solo metadato local, no reescribe
     * el archivo). Un título vacío o nulo restablece el título original.
     */
    suspend fun setSongTitle(path: String, title: String) {
        val normalized = TitleNormalizer.normalize(title)
        val existing = metadataDao.getByPath(path)
        if (existing != null) {
            metadataDao.setTitleOverride(path, normalized)
        } else if (normalized != null) {
            metadataDao.insertOrUpdate(
                SongMetadataEntity(path = path, titleOverride = normalized)
            )
        }
    }

    /** Guarda un género personalizado; "" significa "sin género". */
    suspend fun setSongGenre(path: String, genre: String) {
        val normalized = GenreNormalizer.normalize(genre)
        val existing = metadataDao.getByPath(path)
        if (existing != null) {
            metadataDao.setGenreOverride(path, normalized)
        } else {
            metadataDao.insertOrUpdate(
                SongMetadataEntity(path = path, genreOverride = normalized)
            )
        }
    }

    /** Carpetas agrupadas por folderPath (DATA/RELATIVE_PATH). */
    fun getFoldersFlow(): Flow<List<FolderWithSongs>> = getSongsWithMetadataFlow().map { list ->
        list.groupBy { it.song.folderPath.ifBlank { "/" } }
            .map { (path, songs) -> FolderWithSongs(path, songs) }
            .sortedBy { it.displayName.lowercase(Locale.ROOT) }
    }
}
