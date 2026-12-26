package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeAuditTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun launchedHomeHasNoUnlistedElement() {
        compose.onNodeWithText("Defterin boş").assertIsDisplayed()

        val topics = mapOf("konu" to setOf("Üçgenler"))

        val result = ScreenAuditor(compose, listOf("Ana ekran"), expected = emptyList(), values = topics).audit()

        // Ana ekrana düğme gelince bu satır kırılır; o ekranı yazan testini buraya bağlar.
        assertEquals(emptyList<String>(), result.matched.map { it.code })
    }
}
