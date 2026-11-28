package com.jesus.audioclean.ui.songs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jesus.audioclean.AudioCleanApplication
import com.jesus.audioclean.data.model.FolderWithSongs
import com.jesus.audioclean.data.model.SongWithMetadata
import com.jesus.audioclean.data.model.SortOrder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * ViewModel para la lista de canciones, búsqueda, pestañas y favoritos.
 */
class SongsViewModel(
    private val application: AudioCleanApplication
) : ViewModel() {

    private val repository = application.musicRepository

    private val _uiState = MutableStateFlow(SongsUiState())
    val uiState: StateFlow<SongsUiState> = _uiState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    /** Orden actual de la biblioteca (se guarda al cambiarlo). */
    val sortOrder: StateFlow<SortOrder> = repository.sortOrder

    init {
        observeSongs()
        observeFolders()
    }

    private fun filterSongs(songs: List<SongWithMetadata>, query: String): List<SongWithMetadata> {
        if (query.isBlank()) return songs
        val q = query.lowercase(Locale.ROOT).trim()
        return songs.filter {
            it.song.displayTitle.lowercase(Locale.ROOT).contains(q) ||
                it.song.displayArtist.lowercase(Locale.ROOT).contains(q) ||
                it.song.displayAlbum.lowercase(Locale.ROOT).contains(q) ||
                it.song.displayGenre.lowercase(Locale.ROOT).contains(q)
        }
    }

    private fun loadSongs() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            repository.scanSongs()
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(isLoading = false, error = null)
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = e.message ?: "Error al escanear canciones"
                        )
                    }
                }
        }
    }

    /**
     * Observa canciones y búsqueda. Si el flujo de Room falla, no se deja
     * de actualizar para siempre: se reintenta tras una pausa (antes el
     * `catch` completaba el flujo y la lista quedaba congelada).
     */
    private fun observeSongs() {
        viewModelScope.launch {
            while (true) {
                try {
                    combine(
                        repository.getSongsWithMetadataFlow(),
                        _searchQuery
                    ) { songs, query ->
                        Pair(songs, query)
                    }.collect { (songs, query) ->
                        _uiState.update { state ->
                            state.copy(
                                songs = songs,
                                filteredSongs = filterSongs(songs, query),
                                error = null
                            )
                        }
                    }
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update { it.copy(error = e.message ?: "Error al cargar canciones") }
                    delay(5000)
                }
            }
        }
    }

    private fun observeFolders() {
        viewModelScope.launch {
            try {
                repository.getFoldersFlow().collect { list ->
                    _uiState.update { it.copy(folders = list) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Las carpetas son una vista derivada; si falla, Pistas sigue funcionando.
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        _uiState.update { state ->
            state.copy(filteredSongs = filterSongs(state.songs, query))
        }
    }

    fun refresh() = loadSongs()

    /** Cambia el orden de la biblioteca y lo guarda para la próxima vez. */
    fun setSortOrder(order: SortOrder) {
        repository.setSortOrder(order)
    }

    fun toggleFavorite(songWithMetadata: SongWithMetadata) {
        toggleFavorite(songWithMetadata.song.path)
    }

    fun toggleFavorite(path: String) {
        viewModelScope.launch {
            repository.toggleFavorite(path)
        }
    }

    fun updateSongGenre(path: String, genre: String) {
        viewModelScope.launch {
            repository.setSongGenre(path, genre)
        }
    }

    /** Guarda un título personalizado (vacío = restablecer el original). */
    fun updateSongTitle(path: String, title: String) {
        viewModelScope.launch {
            repository.setSongTitle(path, title)
        }
    }

    fun onSongDeleted(path: String) {
        viewModelScope.launch {
            repository.removeSongMetadata(path)
            loadSongs()
        }
    }

    class Factory(
        private val application: AudioCleanApplication
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SongsViewModel(application) as T
        }
    }
}

data class SongsUiState(
    val songs: List<SongWithMetadata> = emptyList(),
    val filteredSongs: List<SongWithMetadata> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val folders: List<FolderWithSongs> = emptyList(),
)
