package com.jesus.audioclean.data.util

import com.jesus.audioclean.data.model.Song
import com.jesus.audioclean.data.model.SongWithMetadata
import com.jesus.audioclean.data.model.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class SongSortingTest {

    @Test
    fun titleSortIsCaseInsensitive() {
        val songs = listOf(
            song("/b.mp3", "banana", 0),
            song("/a.mp3", "Manzana", 0),
            song("/c.mp3", "CEREZA", 0)
        )
        val sorted = SongSorting.sortSongs(songs, SortOrder.TITLE_ASC)
        assertEquals(listOf("/b.mp3", "/c.mp3", "/a.mp3"), sorted.map { it.song.path })
    }

    @Test
    fun playCountSortBreaksTiesByTitle() {
        val songs = listOf(
            song("/b.mp3", "Beta", 5),
            song("/a.mp3", "Alfa", 5),
            song("/c.mp3", "Gamma", 9)
        )
        val sorted = SongSorting.sortSongs(songs, SortOrder.PLAY_COUNT_DESC)
        assertEquals(listOf("/c.mp3", "/a.mp3", "/b.mp3"), sorted.map { it.song.path })
    }

    private fun song(path: String, title: String, playCount: Int) = SongWithMetadata(
        song = Song(
            id = path.hashCode().toLong(),
            path = path,
            title = title,
            artist = "",
            album = "",
            duration = 1
        ),
        isFavorite = false,
        playCount = playCount
    )
}
