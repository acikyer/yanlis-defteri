package com.yanlisdefteri.app.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TurkishSuffixTest {
    @Test
    fun suffixFollowsTheSpokenLastWord() {
        val expected =
            "0’ı 1’i 2’si 3’ü 4’ü 5’i 6’sı 7’si 8’i 9’u 10’u 11’i 16’sı 20’si 30’u 40’ı 50’si 60’ı 70’i 80’i 90’ı 100’ü"
        val numbers = listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 16, 20, 30, 40, 50, 60, 70, 80, 90, 100)

        assertEquals(expected, numbers.joinToString(" ", transform = ::withPossessiveSuffix))
    }

    @Test
    fun largeNumbers() {
        assertEquals("200’ü", withPossessiveSuffix(200))
        assertEquals("1000’i", withPossessiveSuffix(1_000))
        assertEquals("1006’sı", withPossessiveSuffix(1_006))
        assertEquals("2000000’u", withPossessiveSuffix(2_000_000))
        assertEquals("1000000000’ı", withPossessiveSuffix(1_000_000_000))
        assertThrows(IllegalArgumentException::class.java) { withPossessiveSuffix(-1) }
    }
}
