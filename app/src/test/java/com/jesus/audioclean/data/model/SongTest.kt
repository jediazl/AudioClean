package com.jesus.audioclean.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tests de los textos que se muestran cuando MediaStore devuelve
 * campos vacíos: nunca debe verse una línea en blanco en la lista.
 */
class SongTest {

    private fun song(
        title: String = "Título",
        artist: String = "Artista",
        album: String = "Álbum",
        genre: String = "Pop"
    ) = Song(
        id = 1L,
        path = "/music/track.mp3",
        title = title,
        artist = artist,
        album = album,
        duration = 180_000L,
        genre = genre
    )

    @Test
    fun keepsRealValues() {
        val track = song()
        assertEquals("Título", track.displayTitle)
        assertEquals("Artista", track.displayArtist)
        assertEquals("Álbum", track.displayAlbum)
        assertEquals("Pop", track.displayGenre)
    }

    @Test
    fun blankFieldsFallBackToUnknownLabels() {
        val track = song(title = "", artist = "  ", album = "", genre = "")
        assertEquals("Título desconocido", track.displayTitle)
        assertEquals("Artista desconocido", track.displayArtist)
        assertEquals("Álbum desconocido", track.displayAlbum)
        assertEquals("Sin género", track.displayGenre)
    }
}
