package com.jesus.audioclean.player

import com.jesus.audioclean.data.model.Song

/**
 * Estado actual del reproductor de música.
 */
data class PlayerState(
    val currentSong: Song? = null,
    val currentPosition: Long = 0L,
    val duration: Long = 0L,
    val isPlaying: Boolean = false,
    val shuffleMode: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playlist: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    /** Último error de reproducción, para mostrarlo una vez en la UI. */
    val playbackError: String? = null
) {
    val progress: Float
        get() = if (duration > 0) (currentPosition.toFloat() / duration).coerceIn(0f, 1f) else 0f

    val hasNext: Boolean
        get() = when {
            repeatMode == RepeatMode.ONE -> true
            playlist.isEmpty() -> false
            shuffleMode -> true
            currentIndex < playlist.lastIndex -> true
            // Con "repetir todo" la última pista vuelve a enlazar con la primera.
            repeatMode == RepeatMode.ALL -> true
            else -> false
        }

    val hasPrevious: Boolean
        get() = currentPosition > 3000 ||
            (playlist.isNotEmpty() && (currentIndex > 0 || shuffleMode || repeatMode == RepeatMode.ALL))
}

enum class RepeatMode {
    OFF,
    ONE,
    ALL;

    /** Siguiente modo del botón de repetición: apagado → todo → una → apagado. */
    fun next(): RepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }
}
