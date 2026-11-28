package com.jesus.audioclean.ui.songs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jesus.audioclean.AudioCleanApplication
import com.jesus.audioclean.data.model.FolderWithSongs
import com.jesus.audioclean.data.model.SongWithMetadata
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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

    init {
        observeSongs()
        observeFolders()
    }

    private fun filterSongs(songs: List<SongWithMetadata>, query: String): List<SongWithMetadata> {
        if (query.isBlank()) return songs
        val q = query.lowercase().trim()
        return songs.filter {
            it.song.displayTitle.lowercase().contains(q) ||
                it.song.displayArtist.lowercase().contains(q) ||
                it.song.displayAlbum.lowercase().contains(q) ||
                it.song.displayGenre.lowercase().contains(q)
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

    private fun observeSongs() {
        viewModelScope.launch {
            combine(
                repository.getSongsWithMetadataFlow(),
                _searchQuery
            ) { songs, query ->
                Pair(songs, query)
            }
                .catch { e ->
                    _uiState.update { it.copy(error = e.message ?: "Error al cargar canciones") }
                }
                .collect { (songs, query) ->
                    _uiState.update { state ->
                        state.copy(
                            songs = songs,
                            filteredSongs = filterSongs(songs, query),
                            error = null
                        )
                    }
                }
        }
    }

    private fun observeFolders() {
        viewModelScope.launch {
            repository.getFoldersFlow()
                .catch { _ -> }
                .collect { list -> _uiState.update { it.copy(folders = list) } }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        _uiState.update { state ->
            state.copy(filteredSongs = filterSongs(state.songs, query))
        }
    }

    fun refresh() = loadSongs()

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

    fun onSongDeleted(path: String) {
        viewModelScope.launch {
            repository.removeSongMetadata(path)
            loadSongs()
        }
    }

    fun getFoldersFlow() = repository.getFoldersFlow()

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
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val folders: List<FolderWithSongs> = emptyList(),
)
