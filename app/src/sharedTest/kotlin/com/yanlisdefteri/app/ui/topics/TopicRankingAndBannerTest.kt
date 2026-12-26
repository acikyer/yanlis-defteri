package com.yanlisdefteri.app.ui.topics

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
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
class TopicRankingAndBannerTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    @Test
    fun rankingReportsTopicAndBack() {
        val files =
            compose.captureScreen("topics-ranking") {
                TopicRankingScreen(content(), { events += it }, { events += "back" })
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

        assertEquals(listOf("Basınç", "back"), events)
    }

    @Test
    fun rankingEmptyState() {
        compose.setContent { YanlisDefteriTheme { TopicRankingScreen(content(emptyList()), {}, {}) } }

        compose.onNodeWithText("Bekleyen yanlış yok").assertIsDisplayed()
    }

    @Test
    fun bannerReportsClick() {
        val files =
            compose.captureScreen("topics-banner") {
                RepeatedMistakeBanner(
                    RepeatedMistake("olasilik", "Olasılık", 5),
                    { events += "banner" },
                    Modifier.padding(horizontal = 20.dp),
                )
            }

        assertTrue(files.all { it.length() > 0 })
        compose.onNodeWithText("Konudaki sorulara bak").assertIsDisplayed()
        compose.onNodeWithText("Olasılık konusunda bu ay 5. yanlış").assertHeightIsAtLeast(48.dp).performClick()

        assertEquals(listOf("banner"), events)
    }
}
