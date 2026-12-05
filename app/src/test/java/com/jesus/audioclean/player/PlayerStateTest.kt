package com.jesus.audioclean.player

import com.jesus.audioclean.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests de la lógica pura de [PlayerState] y [RepeatMode]:
 * progreso de la barra y disponibilidad de "Siguiente"/"Anterior".
 */
class PlayerStateTest {

    private fun song(index: Int) = Song(
        id = index.toLong(),
        path = "/music/song$index.mp3",
        title = "Canción $index",
        artist = "Artista",
        album = "Álbum",
        duration = 180_000L
    )

    private val playlist = listOf(song(0), song(1), song(2))

    private fun state(
        position: Long = 0L,
        duration: Long = 0L,
        index: Int = 0,
        shuffle: Boolean = false,
        repeat: RepeatMode = RepeatMode.OFF,
        songs: List<Song> = playlist
    ) = PlayerState(
        currentSong = songs.getOrNull(index),
        currentPosition = position,
        duration = duration,
        shuffleMode = shuffle,
        repeatMode = repeat,
        playlist = songs,
        currentIndex = index
    )

    @Test
    fun progressIsZeroWhenDurationIsUnknown() {
        assertEquals(0f, state(position = 5_000L).progress, 0.0001f)
    }

    @Test
    fun progressReflectsPositionOverDuration() {
        assertEquals(0.25f, state(position = 45_000L, duration = 180_000L).progress, 0.0001f)
    }

    @Test
    fun progressIsClampedToValidRange() {
        assertEquals(1f, state(position = 999_000L, duration = 180_000L).progress, 0.0001f)
        assertEquals(0f, state(position = -1_000L, duration = 180_000L).progress, 0.0001f)
    }

    @Test
    fun hasNextIsFalseWithoutPlaylist() {
        assertFalse(state(songs = emptyList(), index = -1).hasNext)
    }

    @Test
    fun hasNextIsTrueInTheMiddleOfTheList() {
        assertTrue(state(index = 1).hasNext)
    }

    @Test
    fun hasNextIsFalseOnLastSongWithoutRepeat() {
        assertFalse(state(index = playlist.lastIndex).hasNext)
    }

    @Test
    fun hasNextIsTrueOnLastSongWhenRepeatingAll() {
        assertTrue(state(index = playlist.lastIndex, repeat = RepeatMode.ALL).hasNext)
    }

    @Test
    fun hasNextIsTrueOnLastSongWhenRepeatingOne() {
        assertTrue(state(index = playlist.lastIndex, repeat = RepeatMode.ONE).hasNext)
    }

    @Test
    fun hasNextIsTrueInShuffleEvenOnLastIndex() {
        assertTrue(state(index = playlist.lastIndex, shuffle = true).hasNext)
    }

    @Test
    fun hasPreviousIsFalseAtTheStartOfTheFirstSong() {
        assertFalse(state(index = 0, position = 1_000L).hasPrevious)
    }

    @Test
    fun hasPreviousIsTrueAfterThreeSeconds() {
        assertTrue(state(index = 0, position = 3_001L).hasPrevious)
    }

    @Test
    fun hasPreviousIsTrueWhenNotFirstInList() {
        assertTrue(state(index = 1).hasPrevious)
    }

    @Test
    fun repeatModeCyclesOffAllOne() {
        assertEquals(RepeatMode.ALL, RepeatMode.OFF.next())
        assertEquals(RepeatMode.ONE, RepeatMode.ALL.next())
        assertEquals(RepeatMode.OFF, RepeatMode.ONE.next())
    }
}
