package com.jesus.audioclean.data.model

/**
 * Canción con metadatos adicionales para la UI.
 */
data class SongWithMetadata(
    val song: Song,
    val isFavorite: Boolean,
    val playCount: Int
)
