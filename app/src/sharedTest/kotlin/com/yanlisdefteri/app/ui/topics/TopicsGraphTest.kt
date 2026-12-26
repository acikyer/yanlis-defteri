package com.yanlisdefteri.app.ui.topics

import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.navigation.TopicRankingRoute
import com.yanlisdefteri.app.ui.navigation.TopicsRoute
import com.yanlisdefteri.app.ui.navigation.TopicsSources
import com.yanlisdefteri.app.ui.navigation.topicsGraph
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.core.model.NotebookEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

private const val BOOK_ROUTE = "book"

@RunWith(AndroidJUnit4::class)
class TopicsGraphTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private fun show(entries: Flow<List<NotebookEntry>> = flowOf(fixtureEntries)) {
        compose.setContent {
            val navController = rememberNavController()
            YanlisDefteriTheme {
                NavHost(navController, startDestination = TopicsRoute) {
                    topicsGraph(
                        sources = TopicsSources(flowOf(CurriculumParser.bundled()), entries),
                        onOpenTopic = { events += "topic:$it" },
                        onOpenBook = { book, test ->
                            events += "book:$book:$test"
                            navController.navigate(BOOK_ROUTE)
                        },
                        onOpenRanking = { navController.navigate(TopicRankingRoute) },
                        onBack = { navController.popBackStack() },
                    )
                    composable(BOOK_ROUTE) {
                        Text("Kitap hedefi", Modifier.clickable { navController.popBackStack() })
                    }
                }
            }
        }
    }

    private fun openTargetAndReturn(text: String) {
        compose.onNodeWithText(text).performClick()
        waitFor("Kitap hedefi")
        compose.onNodeWithText("Kitaplar").assertDoesNotExist()
        compose.onNodeWithText("Kitap hedefi").performClick()
        waitFor("Kitaplar")
        compose.onNodeWithText("Kitaplar").assertIsSelected()
    }

    private fun waitFor(text: String) =
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }

    @Test
    fun rankingOpensAndGoesBack() {
        show()
        waitFor(PROBABILITY_NAME)

        compose.onNodeWithContentDescription("Liste olarak gör").performClick()
        waitFor("Basınç")
        compose.onNodeWithText("Basınç").performClick()
        compose.onNodeWithContentDescription("Geri").performClick()
        waitFor("17 yanlış tekrar bekliyor. En çok $PROBABILITY_NAME.")

        assertEquals(listOf("topic:$PRESSURE"), events)
    }

    @Test
    fun readErrorIsShownAndRetryReconnects() {
        var fail = true
        show(
            flow {
                if (fail) throw IOException("okuma")
                emit(fixtureEntries)
            },
        )
        waitFor("Sorular açılamadı")

        fail = false
        compose.onNodeWithText("Tekrar dene").performClick()

        waitFor(PROBABILITY_NAME)
        compose.onNodeWithText("Sorular açılamadı").assertDoesNotExist()
    }

    @Test
    fun tabIsKeptAfterReturningAndBookClicksAreReported() {
        show()
        waitFor(PROBABILITY_NAME)
        compose.onNodeWithText("Kitaplar").performClick()

        openTargetAndReturn("Fen soru bankası")
        openTargetAndReturn("Test 20")

        assertEquals(listOf("book:Fen soru bankası:null", "book:Fen soru bankası:20"), events)
    }
}
