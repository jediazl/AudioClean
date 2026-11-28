package com.jesus.audioclean.data.model

import java.util.Locale

/**
 * Género de música desde MediaStore.Audio.Genres.
 */
data class Genre(
    val name: String,
    val songCount: Int
)

/** Groups songs by their displayed genre, treating case-only differences as the same category. */
fun countSongsByGenre(songs: List<Song>): List<Genre> {
    val namesByKey = linkedMapOf<String, String>()
    val countsByKey = linkedMapOf<String, Int>()
    songs.forEach { song ->
        val name = song.displayGenre.trim().ifBlank { "Sin género" }
        val key = name.lowercase(Locale.ROOT)
        namesByKey.putIfAbsent(key, name)
        countsByKey[key] = (countsByKey[key] ?: 0) + 1
    }
    return countsByKey.map { (key, count) -> Genre(namesByKey.getValue(key), count) }
        .sortedBy { it.name.lowercase(Locale.ROOT) }
}
