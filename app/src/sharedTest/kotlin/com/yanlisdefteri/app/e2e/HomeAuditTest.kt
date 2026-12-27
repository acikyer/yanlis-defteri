package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
open class HomeAuditTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun launchedHomeHasNoUnlistedElement() {
        compose.waitUntil(WAIT_MS) { compose.onAllNodesWithText(WELCOME).fetchSemanticsNodes().isNotEmpty() }

        val topics = mapOf("konu" to setOf("Üçgenler"))
        // Boş defterde yalnız ayarlar, iki ekleme düğmesi ve alt menü görünür.
        val expected = listOf("ANA-02", "ANA-03", "ANA-04", "GEZ-01", "GEZ-02", "GEZ-03", "GEZ-04", "GEZ-05")

        val result = ScreenAuditor(compose, listOf("Ana ekran", "Ortak alt menü"), expected, topics).audit()

        assertEquals(expected, result.matched.map { it.code }.sorted())
    }

    private companion object {
        const val WELCOME = "İlk yanlışını ekle"
        const val WAIT_MS = 5_000L
    }
}
