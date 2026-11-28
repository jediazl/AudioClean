package com.jesus.audioclean.data.util

/**
 * Normaliza títulos de canciones para mostrarlos y guardarlos como
 * título personalizado (solo metadato local, nunca reescribe el archivo).
 *
 * - Recorta espacios y colapsa espacios internos.
 * - Quita la extensión de audio final (.mp3, .flac, ...).
 * - Quita prefijos de número de pista: "01 - ", "01. ", "01_".
 * - Quita prefijos entre corchetes o paréntesis: "[Remaster] ", "(2020) ".
 *
 * Devuelve `null` cuando no queda un título usable (para borrar el
 * título personalizado y volver al título original del archivo).
 */
object TitleNormalizer {

    private val AUDIO_EXTENSIONS = setOf(
        "mp3", "wav", "ogg", "m4a", "flac", "aac", "opus", "mka"
    )

    private val TRACK_NUMBER_PREFIX = Regex("^\\d{1,3}\\s*[-._]\\s*")
    private val BRACKET_PREFIX = Regex("^(\\[[^\\]]*\\]|\\([^\\)]*\\))\\s*")

    fun normalize(raw: String?): String? {
        var title = raw?.trim() ?: return null
        // Quita la extensión solo si es de audio (no toca "Mi.Canción" sin extensión).
        val extension = title.substringAfterLast('.', "")
        if (extension.lowercase() in AUDIO_EXTENSIONS && title.contains('.')) {
            title = title.substringBeforeLast('.').trim()
        }
        // Quita prefijos repetidos: "[Remaster] 01 - Canción".
        var previous: String
        do {
            previous = title
            title = title.replace(BRACKET_PREFIX, "").trim()
            title = title.replace(TRACK_NUMBER_PREFIX, "").trim()
        } while (title != previous)
        title = title.replace(Regex("\\s+"), " ").trim()
        return title.ifBlank { null }
    }
}
