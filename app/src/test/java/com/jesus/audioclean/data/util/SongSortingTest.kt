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
    fun titleSortDescendingIsReverseAlphabetical() {
        val songs = listOf(
            song("/a.mp3", "Alfa", 0),
            song("/b.mp3", "Beta", 0),
            song("/c.mp3", "Gamma", 0)
        )
        val sorted = SongSorting.sortSongs(songs, SortOrder.TITLE_DESC)
        assertEquals(listOf("/c.mp3", "/b.mp3", "/a.mp3"), sorted.map { it.song.path })
    }

    @Test
    fun titleSortBreaksTiesByArtist() {
        val songs = listOf(
            song("/b.mp3", "Igual", 0, artist = "Zeta"),
            song("/a.mp3", "Igual", 0, artist = "Alfa")
        )
        val sorted = SongSorting.sortSongs(songs, SortOrder.TITLE_ASC)
        assertEquals(listOf("/a.mp3", "/b.mp3"), sorted.map { it.song.path })
    }

    @Test
    fun artistSortBreaksTiesByTitle() {
        val songs = listOf(
            song("/b.mp3", "Beta", 0, artist = "Alfa"),
            song("/a.mp3", "Alfa", 0, artist = "Alfa"),
            song("/c.mp3", "Gamma", 0, artist = "Zeta")
        )
        val sorted = SongSorting.sortSongs(songs, SortOrder.ARTIST_ASC)
        assertEquals(listOf("/a.mp3", "/b.mp3", "/c.mp3"), sorted.map { it.song.path })
    }

    @Test
    fun albumSortBreaksTiesByTitle() {
        val songs = listOf(
            song("/b.mp3", "Beta", 0, album = "Disco Uno"),
            song("/a.mp3", "Alfa", 0, album = "Disco Uno"),
            song("/c.mp3", "Gamma", 0, album = "Disco Dos")
        )
        val sorted = SongSorting.sortSongs(songs, SortOrder.ALBUM_ASC)
        // "Disco Dos" < "Disco Uno": Gamma va primero; luego Alfa y Beta por título.
        assertEquals(listOf("/c.mp3", "/a.mp3", "/b.mp3"), sorted.map { it.song.path })
    }

    @Test
    fun dateAddedSortIsNewestFirstAndUnknownLast() {
        val songs = listOf(
            song("/old.mp3", "Vieja", 0, dateAdded = 1_000L),
            song("/unknown.mp3", "SinFecha", 0, dateAdded = 0L),
            song("/new.mp3", "Nueva", 0, dateAdded = 2_000L)
        )
        val sorted = SongSorting.sortSongs(songs, SortOrder.DATE_ADDED_DESC)
        assertEquals(listOf("/new.mp3", "/old.mp3", "/unknown.mp3"), sorted.map { it.song.path })
    }

    @Test
    fun dateAddedSortBreaksTiesByTitle() {
        val songs = listOf(
            song("/b.mp3", "Beta", 0, dateAdded = 1_000L),
            song("/a.mp3", "Alfa", 0, dateAdded = 1_000L)
        )
        val sorted = SongSorting.sortSongs(songs, SortOrder.DATE_ADDED_DESC)
        assertEquals(listOf("/a.mp3", "/b.mp3"), sorted.map { it.song.path })
    }

    @Test
    fun unknownSavedSortOrderFallsBackToTitleAsc() {
        assertEquals(SortOrder.TITLE_ASC, SortOrder.fromNameOrDefault("NO_EXISTE"))
        assertEquals(SortOrder.TITLE_ASC, SortOrder.fromNameOrDefault(null))
        assertEquals(SortOrder.ARTIST_ASC, SortOrder.fromNameOrDefault("ARTIST_ASC"))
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

    private fun song(
        path: String,
        title: String,
        playCount: Int,
        artist: String = "",
        album: String = "",
        dateAdded: Long = 0
    ) = SongWithMetadata(
        song = Song(
            id = path.hashCode().toLong(),
            path = path,
            title = title,
            artist = artist,
            album = album,
            duration = 1,
            dateAdded = dateAdded
        ),
        isFavorite = false,
        playCount = playCount
    )
}
