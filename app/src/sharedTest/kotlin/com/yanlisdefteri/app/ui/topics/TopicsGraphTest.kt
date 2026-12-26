package com.yanlisdefteri.app.ui.topics

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.navigation.TopicRankingRoute
import com.yanlisdefteri.app.ui.navigation.TopicsRoute
import com.yanlisdefteri.app.ui.navigation.topicsGraph
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TopicsGraphTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private fun show() {
        compose.setContent {
            val navController = rememberNavController()
            YanlisDefteriTheme {
                NavHost(navController, startDestination = TopicsRoute) {
                    topicsGraph(
                        source = FakeMistakeSource(),
                        onOpenTopic = { events += "topic:$it" },
                        onOpenBook = { book, test -> events += "book:$book:$test" },
                        onOpenRanking = { navController.navigate(TopicRankingRoute) },
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }

    private fun waitFor(text: String) =
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }

    @Test
    fun rankingOpensAndGoesBack() {
        show()
        waitFor("Olasılık")

        compose.onNodeWithContentDescription("Liste olarak gör").performClick()
        waitFor("Basınç")
        compose.onNodeWithText("Basınç").performClick()
        compose.onNodeWithContentDescription("Geri").performClick()
        waitFor("17 yanlış tekrar bekliyor. En çok Olasılık.")

        assertEquals(listOf("topic:Basınç"), events)
    }

    @Test
    fun tabIsKeptAfterReturningAndBookClicksAreReported() {
        show()
        waitFor("Olasılık")
        compose.onNodeWithText("Kitaplar").performClick()

        compose.onNodeWithText("Fen soru bankası").assertIsDisplayed().performClick()
        compose.onNodeWithText("Test 20").performClick()

        compose.onNodeWithText("Kitaplar").assertIsSelected()
        assertEquals(listOf("book:Fen soru bankası:null", "book:Fen soru bankası:20"), events)
    }
}
