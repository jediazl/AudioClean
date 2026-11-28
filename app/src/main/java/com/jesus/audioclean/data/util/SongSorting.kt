package com.jesus.audioclean.data.util

import com.jesus.audioclean.data.model.SongWithMetadata
import com.jesus.audioclean.data.model.SortOrder
import java.util.Locale

/**
 * Ordenamiento puro de la lista (sin Android ni Room), para poder
 * probarlo con tests unitarios.
 *
 * Se ordena por lo que se muestra en pantalla (displayTitle /
 * displayArtist / displayAlbum, que ya incluyen el título
 * personalizado), con desempate por título para que el orden sea
 * estable. Las comparaciones usan Locale.ROOT para no depender del
 * idioma del dispositivo.
 */
object SongSorting {

    fun sortSongs(
        songs: List<SongWithMetadata>,
        order: SortOrder
    ): List<SongWithMetadata> = when (order) {
        SortOrder.TITLE_ASC -> songs.sortedWith(
            compareBy<SongWithMetadata> { it.song.displayTitle.lowercase(Locale.ROOT) }
                .thenBy { it.song.displayArtist.lowercase(Locale.ROOT) }
        )
        SortOrder.TITLE_DESC -> songs.sortedWith(
            compareByDescending<SongWithMetadata> { it.song.displayTitle.lowercase(Locale.ROOT) }
                .thenBy { it.song.displayArtist.lowercase(Locale.ROOT) }
        )
        SortOrder.ARTIST_ASC -> songs.sortedWith(
            compareBy<SongWithMetadata> { it.song.displayArtist.lowercase(Locale.ROOT) }
                .thenBy { it.song.displayTitle.lowercase(Locale.ROOT) }
        )
        SortOrder.ALBUM_ASC -> songs.sortedWith(
            compareBy<SongWithMetadata> { it.song.displayAlbum.lowercase(Locale.ROOT) }
                .thenBy { it.song.displayTitle.lowercase(Locale.ROOT) }
        )
        SortOrder.DATE_ADDED_DESC -> songs.sortedWith(
            // 0 = fecha desconocida: va al final porque es el valor más bajo.
            compareByDescending<SongWithMetadata> { it.song.dateAdded }
                .thenBy { it.song.displayTitle.lowercase(Locale.ROOT) }
        )
        SortOrder.PLAY_COUNT_DESC -> songs.sortedWith(
            compareByDescending<SongWithMetadata> { it.playCount }
                .thenBy { it.song.displayTitle.lowercase(Locale.ROOT) }
        )
    }
}
