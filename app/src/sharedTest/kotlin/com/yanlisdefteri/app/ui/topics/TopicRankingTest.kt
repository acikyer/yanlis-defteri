package com.yanlisdefteri.app.ui.topics

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TopicRankingTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    @Test
    fun rankingReportsTopicAndBack() {
        val files =
            compose.captureScreen("topics-ranking") {
                TopicRankingScreen(content(), { events += it }, { events += "back" }, {})
            }

        assertTrue(files.all { it.length() > 0 })
        compose.onNodeWithText("Yanlış konular").assertIsDisplayed()
        compose.onNodeWithText("Çoktan aza, bütün dersler").assertIsDisplayed()
        compose
            .onNodeWithText("Basınç")
            .assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "4 yanlış bekliyor"))
            .performClick()
        compose.onNodeWithContentDescription("Geri").performClick()

        assertEquals(listOf(PRESSURE, "back"), events)
    }

    @Test
    fun rankingEmptyState() {
        compose.setContent { YanlisDefteriTheme { TopicRankingScreen(content(emptyList()), {}, {}, {}) } }

        compose.onNodeWithText("Bekleyen yanlış yok").assertIsDisplayed()
    }

    @Test
    fun failedStateOffersRetryAndKeepsBack() {
        compose.setContent {
            YanlisDefteriTheme {
                TopicRankingScreen(TopicsUiState.Failed, {}, { events += "back" }, { events += "retry" })
            }
        }

        compose.onNodeWithText("Sorular açılamadı").assertIsDisplayed()
        compose.onNodeWithText("Tekrar dene").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Geri").performClick()

        assertEquals(listOf("retry", "back"), events)
    }
}
