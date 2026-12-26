package com.yanlisdefteri.app.ui.navigation

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.results.FakeResultsGateway
import com.yanlisdefteri.app.ui.results.ResultsSnapshot
import com.yanlisdefteri.app.ui.results.draft
import com.yanlisdefteri.app.ui.results.pair
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ResultsGraphTest {
    @get:Rule
    val compose = createComposeRule()

    private val gateway =
        FakeResultsGateway(
            ResultsSnapshot(listOf(draft(1), draft(2, duplicateOf = 50), draft(3, duplicateOf = 51))),
        ).also { it.pairs.value = mapOf(2L to pair(topic = "Olasılık"), 3L to pair(topic = "Basınç")) }

    private val events = mutableListOf<String>()
    private lateinit var navController: NavHostController

    private fun start() {
        compose.setContent {
            YanlisDefteriTheme {
                navController = rememberNavController()
                NavHost(navController, startDestination = HomeRoute) {
                    composable<HomeRoute> { Text("ana") }
                    resultsGraph(
                        navController = navController,
                        gateway = gateway,
                        onEdit = { events += "edit $it" },
                        onRetake = { events += "retake $it" },
                        onSplit = { events += "split $it" },
                        onSaved = { events += "saved" },
                    )
                }
            }
        }
        compose.runOnUiThread { navController.navigate(ResultsRoute) }
    }

    @Test
    fun son01BackReturnsHomeAndKeepsDrafts() {
        start()

        compose.onNodeWithContentDescription("Geri").performClick()

        compose.onNodeWithText("ana").assertExists()
        assertEquals(3, gateway.snapshot.value.drafts.size)
        assertEquals(emptyList<String>(), gateway.calls)
    }

    @Test
    fun ayn01BackLeavesDuplicateUndecided() {
        start()
        compose.onNodeWithText("2 soru defterde zaten var").performClick()

        compose.onNodeWithContentDescription("Geri").performClick()

        compose.onNodeWithText("2 soru defterde zaten var").assertExists()
        assertEquals(emptyList<String>(), gateway.calls)
    }

    @Test
    fun ayn02AndAyn03DecisionsWalkThroughDuplicatesThenReturn() {
        start()
        compose.onNodeWithText("2 soru defterde zaten var").performClick()

        compose.onNodeWithText("Yenisini ekleme").performClick()
        compose.onNodeWithText("12 Aralık, Basınç").assertExists()
        compose.onNodeWithText("Farklı soru, ikisi de kalsın").performClick()

        compose.onNodeWithText("2 soru hazır").assertExists()
        compose.onNodeWithText("defterde zaten var", substring = true).assertDoesNotExist()
        assertEquals(listOf("discard 2", "keepBoth 3"), gateway.calls)
    }

    @Test
    fun duplicateScreenClosesWhenPairIsDeletedElsewhere() {
        start()
        compose.onNodeWithText("2 soru defterde zaten var").performClick()

        compose.runOnUiThread { gateway.pairs.value = emptyMap() }

        compose.onNodeWithText("3 soru hazır").assertExists()
    }

    @Test
    fun son06SavedQuestionsOpenNotebookOnce() {
        gateway.snapshot.value = ResultsSnapshot(listOf(draft(1)))
        start()

        compose.onNodeWithText("1 soruyu deftere kaydet").performClick()
        compose.waitForIdle()

        assertEquals(listOf("saved"), events)
        assertEquals(listOf("save [1]"), gateway.calls)
    }
}
