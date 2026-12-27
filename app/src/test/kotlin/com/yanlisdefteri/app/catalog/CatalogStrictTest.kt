package com.yanlisdefteri.app.catalog

import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogStrictTest {
    @Test
    fun emptyValueMeansStrict() {
        assertTrue(CatalogStrict.parse(""))
        assertTrue(CatalogStrict.parse("true"))
        assertFalse(CatalogStrict.parse("false"))
        assertFalse(CatalogStrict.parse(null))
    }

    @Test
    fun otherValuesAreRejected() {
        listOf("yes", "1", "TRUE", " ").forEach {
            assertThrows(IllegalArgumentException::class.java) { CatalogStrict.parse(it) }
        }
    }
}
