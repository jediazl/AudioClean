package com.jesus.audioclean.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Entidad Room para almacenar metadatos adicionales de canciones.
 * Persiste favoritos, reproducciones y cambios de género locales.
 */
@Entity(
    tableName = "song_metadata",
    indices = [Index(value = ["path"], unique = true)]
)
data class SongMetadataEntity(
    @PrimaryKey
    val path: String,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    /** Nullable means “use the genre read from the audio file”; blank means explicitly unassigned. */
    val genreOverride: String? = null,
    /** Título personalizado (solo metadato local, no reescribe el archivo).
     *  Nullable means “use the title read from the audio file”. */
    val titleOverride: String? = null
)
