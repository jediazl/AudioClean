package com.jesus.audioclean.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class GenreTest {
    @Test
    fun countsSongsAndGroupsCaseOnlyGenreDifferences() {
        val songs = listOf(
            song("/a.mp3", "Pop"),
            song("/b.mp3", "pop"),
            song("/c.mp3", "Rock"),
            song("/d.mp3", "")
        )

        val genres = countSongsByGenre(songs).associateBy { it.name }

        assertEquals(2, genres["Pop"]?.songCount)
        assertEquals(1, genres["Rock"]?.songCount)
        assertEquals(1, genres["Sin género"]?.songCount)
    }

    private fun song(path: String, genre: String) = Song(
        id = path.hashCode().toLong(),
        path = path,
        title = path,
        artist = "",
        album = "",
        duration = 1,
        genre = genre
    )
}
