package com.jesus.audioclean.data.model

/**
 * Álbum agrupado con sus canciones.
 */
data class AlbumWithSongs(
    val albumKey: String,
    val albumTitle: String,
    val artist: String,
    val songs: List<SongWithMetadata>
)
