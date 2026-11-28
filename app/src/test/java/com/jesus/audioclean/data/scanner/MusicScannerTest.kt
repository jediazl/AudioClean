package com.jesus.audioclean.data.scanner

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests de la lógica pura del escáner (sin ContentResolver ni Room,
 * que necesitan un dispositivo o Robolectric).
 */
class MusicScannerTest {

    @Test
    fun supportedFormatsIncludeNewOnes() {
        assertTrue(MusicScanner.isSupportedFormat("cancion.mp3"))
        assertTrue(MusicScanner.isSupportedFormat("cancion.wav"))
        assertTrue(MusicScanner.isSupportedFormat("cancion.ogg"))
        assertTrue(MusicScanner.isSupportedFormat("cancion.m4a"))
        assertTrue(MusicScanner.isSupportedFormat("cancion.flac"))
        assertTrue(MusicScanner.isSupportedFormat("cancion.aac"))
        assertTrue(MusicScanner.isSupportedFormat("cancion.opus"))
        assertTrue(MusicScanner.isSupportedFormat("cancion.mka"))
    }

    @Test
    fun extensionCheckIsCaseInsensitive() {
        assertTrue(MusicScanner.isSupportedFormat("CANCION.MP3"))
        assertTrue(MusicScanner.isSupportedFormat("cancion.Opus"))
    }

    @Test
    fun unsupportedFormatsAreRejected() {
        assertFalse(MusicScanner.isSupportedFormat("video.mp4"))
        assertFalse(MusicScanner.isSupportedFormat("foto.jpg"))
        assertFalse(MusicScanner.isSupportedFormat("nota.txt"))
        assertFalse(MusicScanner.isSupportedFormat("sin-extension"))
        assertFalse(MusicScanner.isSupportedFormat(""))
    }

    @Test
    fun contentUriWithoutExtensionIsNotTreatedAsAudio() {
        // La comprobación se hace sobre DISPLAY_NAME, nunca sobre una
        // URI de contenido (que no tiene extensión).
        assertFalse(MusicScanner.isSupportedFormat("content://media/external/audio/media/42"))
    }
}
