package com.yanlisdefteri.core.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TestNameTest {
    @Test
    fun numberedNamesTakeOneShape() {
        listOf("62", "test 62", "Test  62", " TEST\u00A062 ", "test62").forEach {
            assertEquals(it, "Test 62", TestName.canonical(it))
        }
    }

    @Test
    fun otherNamesAreKeptAndReuseTheExistingSpelling() {
        assertEquals("Deneme 3", TestName.canonical("  Deneme   3 "))
        assertEquals("Deneme 3", TestName.canonical("DENEME 3", listOf("Test 1", "Deneme 3")))
        assertEquals("deneme 4", TestName.canonical("deneme 4", listOf("Deneme 3")))
        assertEquals("Test 62", TestName.canonical("62", listOf("Test 62")))
    }

    @Test
    fun blankNamesMeanNoTest() {
        assertNull(TestName.canonical(""))
        assertNull(TestName.canonical("   "))
    }
}
