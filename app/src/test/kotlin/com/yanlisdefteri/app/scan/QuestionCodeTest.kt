package com.yanlisdefteri.app.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuestionCodeTest {
    @Test
    fun encodedIdIsReadBack() {
        listOf(1L, 42L, Long.MAX_VALUE).forEach { assertEquals(it, QuestionCode.decode(QuestionCode.encode(it))) }
    }

    @Test
    fun foreignOrBrokenContentIsRejected() {
        listOf("", "42", "https://ornek.com", "YD1:", "YD1:-3", "YD1:0", "YD1:4a", "YD1:99999999999999999999", "yd1:4")
            .forEach { assertNull(it, QuestionCode.decode(it)) }
    }
}
