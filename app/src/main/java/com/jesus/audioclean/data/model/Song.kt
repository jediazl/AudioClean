package com.jesus.audioclean.data.model

/**
 * Representa una canción del dispositivo.
 * @param id ID en MediaStore (para consultas de género)
 * @param path Ruta absoluta del archivo
 * @param title Título de la canción
 * @param artist Artista
 * @param album Álbum
 * @param duration Duración en milisegundos
 * @param genre Género (desde MediaStore.Audio.Genres)
 * @param folderPath Ruta del directorio contenedor (para vista por carpetas)
 * @param dateAdded Fecha en que el archivo se agregó a MediaStore, en
 *   segundos desde epoch (0 = desconocida; va al final al ordenar por fecha)
 */
data class Song(
    val id: Long,
    val path: String,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val genre: String = "",
    val folderPath: String = "",
    val dateAdded: Long = 0
) {
    val displayTitle: String
        get() = title.ifBlank { "Título desconocido" }

    val displayArtist: String
        get() = artist.ifBlank { "Artista desconocido" }

    val displayAlbum: String
        get() = album.ifBlank { "Álbum desconocido" }

    val displayGenre: String
        get() = genre.ifBlank { "Sin género" }
}
