package com.jesus.audioclean.data.util

/**
 * Normaliza géneros escritos por el usuario.
 * Recorta espacios, colapsa espacios internos y pone en mayúscula
 * solo la primera letra (el resto se respeta: "R&B" sigue siendo "R&B").
 * Devuelve "" cuando no hay género (equivale a "Sin género").
 */
object GenreNormalizer {

    fun normalize(raw: String?): String {
        val genre = raw?.trim()?.replace(Regex("\\s+"), " ") ?: ""
        if (genre.isBlank()) return ""
        return genre.replaceFirstChar { it.uppercaseChar() }
    }
}
