package com.jesus.audioclean.data.util

import com.jesus.audioclean.data.model.SongWithMetadata
import com.jesus.audioclean.data.model.SortOrder
import java.util.Locale

/**
 * Ordenamiento puro de la lista (sin Android ni Room), para poder
 * probarlo con tests unitarios.
 */
object SongSorting {

    fun sortSongs(
        songs: List<SongWithMetadata>,
        order: SortOrder
    ): List<SongWithMetadata> = when (order) {
        SortOrder.TITLE_ASC -> songs.sortedWith(
            compareBy { it.song.displayTitle.lowercase(Locale.ROOT) }
        )
        SortOrder.PLAY_COUNT_DESC -> songs.sortedWith(
            compareByDescending<SongWithMetadata> { it.playCount }
                .thenBy { it.song.displayTitle.lowercase(Locale.ROOT) }
        )
    }
}
