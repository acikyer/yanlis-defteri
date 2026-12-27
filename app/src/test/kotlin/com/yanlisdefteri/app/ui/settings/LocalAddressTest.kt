package com.yanlisdefteri.app.ui.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalAddressTest {
    private fun invalid(
        url: String,
        allowed: Boolean,
    ) = ConnectionUiState(apiUrl = url, localHttpAllowed = allowed).urlInvalid

    @Test
    fun plainHttpIsAcceptedOnlyForThePhoneItselfAndOnlyWhenAllowed() {
        listOf("http://127.0.0.1:8080/v1", "http://localhost/v1").forEach {
            assertFalse(it, invalid(it, allowed = true))
            assertTrue(it, invalid(it, allowed = false))
        }
        assertTrue(invalid("http://ornek.test/v1", allowed = true))
    }
}
