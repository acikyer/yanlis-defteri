package com.yanlisdefteri.app.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TurkishAblativeTest {
    @Test
    fun knownAndTurkishNamesGetTheRightSuffix() {
        val expected =
            mapOf(
                "WhatsApp" to "’tan",
                "WhatsApp Business" to "’ten",
                "Galeri" to "’den",
                "Fotoğraflar" to "’dan",
                "Drive" to "’dan",
                "Google Drive" to "’dan",
                "Dosyalar" to "’dan",
                "Mesajlar" to "’dan",
                "Belgeler" to "’den",
                "Sözlük" to "’ten",
                "DOSYALAR" to "’dan",
            )

        expected.forEach { (name, suffix) -> assertEquals(name, suffix, ablativeSuffix(name)) }
    }

    @Test
    fun uncertainNamesGiveNull() {
        listOf("Snapseed", "Photos", "Signal", "", "  ", "123", "şşş").forEach { assertNull(it, ablativeSuffix(it)) }
    }
}
