package com.jesus.audioclean.data.model

/**
 * Carpeta del dispositivo con sus canciones.
 * @param folderPath Ruta o nombre de la carpeta (ej. "Music", "Download", "WhatsApp Audio")
 * @param songs Canciones en esa carpeta
 */
data class FolderWithSongs(
    val folderPath: String,
    val songs: List<SongWithMetadata>
) {
    val displayName: String
        get() = folderPath.ifBlank { "Sin carpeta" }.substringAfterLast('/').ifBlank { folderPath }
}
