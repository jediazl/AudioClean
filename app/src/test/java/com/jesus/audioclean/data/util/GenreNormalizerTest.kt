package com.jesus.audioclean.data.util

import org.junit.Assert.assertEquals
import org.junit.Test

class GenreNormalizerTest {

    @Test
    fun trimsAndCollapsesSpaces() {
        assertEquals("Pop rock", GenreNormalizer.normalize("  pop   rock  "))
    }

    @Test
    fun capitalizesFirstLetterOnly() {
        assertEquals("R&B", GenreNormalizer.normalize("R&B"))
        assertEquals("Pop", GenreNormalizer.normalize("pop"))
    }

    @Test
    fun blankBecomesEmpty() {
        assertEquals("", GenreNormalizer.normalize(null))
        assertEquals("", GenreNormalizer.normalize("   "))
    }
}
