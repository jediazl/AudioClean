package com.jesus.audioclean.data.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TitleNormalizerTest {

    @Test
    fun trimsAndCollapsesSpaces() {
        assertEquals("Mi Canción", TitleNormalizer.normalize("  Mi   Canción  "))
    }

    @Test
    fun stripsAudioExtension() {
        assertEquals("Mi Canción", TitleNormalizer.normalize("Mi Canción.mp3"))
        assertEquals("Mi Canción", TitleNormalizer.normalize("Mi Canción.FLAC"))
    }

    @Test
    fun stripsTrackNumberPrefix() {
        assertEquals("Mi Canción", TitleNormalizer.normalize("01 - Mi Canción"))
        assertEquals("Mi Canción", TitleNormalizer.normalize("12. Mi Canción"))
        assertEquals("Mi Canción", TitleNormalizer.normalize("03_Mi Canción"))
    }

    @Test
    fun stripsBracketPrefix() {
        assertEquals("Mi Canción", TitleNormalizer.normalize("[Remaster] Mi Canción"))
        assertEquals("Mi Canción", TitleNormalizer.normalize("(2020) Mi Canción"))
        assertEquals("Mi Canción", TitleNormalizer.normalize("[Remaster] 01 - Mi Canción"))
    }

    @Test
    fun blankReturnsNull() {
        assertNull(TitleNormalizer.normalize(null))
        assertNull(TitleNormalizer.normalize("   "))
        assertNull(TitleNormalizer.normalize(".mp3"))
    }

    @Test
    fun doesNotStripNonAudioExtension() {
        // "Mi.Canción" sin extensión de audio se respeta tal cual.
        assertEquals("Mi.Canción", TitleNormalizer.normalize("Mi.Canción"))
    }
}
