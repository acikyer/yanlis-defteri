package com.yanlisdefteri.app.ui.navigation

import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.FakeHomeSource
import com.yanlisdefteri.app.testing.FakeNotebookSource
import com.yanlisdefteri.app.testing.TEST_CLOCK
import com.yanlisdefteri.app.testing.fullSummary
import com.yanlisdefteri.app.ui.notebook.SynchronousImages
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val ALL = "4 soru"
private const val ONE_OF_ALL = "1 soru gösteriliyor, toplam 4"
private const val NONE_OF_ALL = "0 soru gösteriliyor, toplam 4"
private const val TOPIC_MAP = "hedef:konular"

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class TabNavigationTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var controller: NavHostController

    @Composable
    private fun App() {
        controller = rememberNavController()
        AppNavHost(FakeHomeSource(fullSummary), FakeNotebookSource(), TEST_CLOCK, navController = controller) {
            composable<TopicsRoute> {
                Text(TOPIC_MAP, Modifier.clickable { controller.openScreen(NotebookRoute(topicId = "Olasılık")) })
            }
            composable<A4Route> { Text("hedef:a4:${it.toRoute<A4Route>().questionIds}") }
        }
    }

    private fun show() = compose.setContent { YanlisDefteriTheme { SynchronousImages { App() } } }

    private fun tab(label: String) = compose.onNode(hasText(label) and isSelectable())

    private fun tap(label: String) = tab(label).performClick()

    private fun shown(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    private fun back() {
        compose.runOnIdle { controller.popBackStack() }
        compose.waitForIdle()
    }

    private fun openTopicFromMap() {
        tap("Konular")
        compose.onNodeWithText(TOPIC_MAP).performClick()
        shown(ONE_OF_ALL)
        tab("Defter").assertIsSelected()
    }

    private fun openRepeatedMistake() {
        compose.onNodeWithText("Olasılık konusunda bu ay 5. yanlış").performScrollTo().performClick()
        shown(NONE_OF_ALL)
    }

    @Test
    fun topicsTabReturnsToMapFromFilteredNotebook() {
        show()
        openTopicFromMap()

        tap("Konular")

        shown(TOPIC_MAP)
        tab("Konular").assertIsSelected()
    }

    @Test
    fun notebookTabDropsTopicFilterAndTopicsStillShowsMap() {
        show()
        openTopicFromMap()

        tap("Defter")
        shown(ALL)
        tap("Konular")

        shown(TOPIC_MAP)
    }

    @Test
    fun notebookTabDropsFilterOfRepeatedMistakeAlert() {
        show()
        openRepeatedMistake()

        tap("Defter")

        shown(ALL)
    }

    @Test
    fun filteredNotebookIsNotRestoredAfterLeavingItByAnotherTab() {
        show()
        openRepeatedMistake()

        tap("Konular")
        tap("Defter")

        shown(ALL)
    }

    @Test
    fun manualFilterSurvivesTabSwitches() {
        show()
        tap("Defter")
        compose.onNode(hasText("Fen", substring = true) and isSelectable()).performClick()
        shown(ONE_OF_ALL)

        tap("Ana ekran")
        tap("Defter")
        shown(ONE_OF_ALL)

        tap("Ana ekran")
        openRepeatedMistake()
        tap("Defter")
        shown(ONE_OF_ALL)
    }

    @Test
    fun selectedQuestionsAreNotReplayedByA4Tab() {
        show()
        tap("Defter")
        compose.onNodeWithText("Sık liste").performClick()
        compose.onNodeWithContentDescription("Basınç seç").performClick()
        compose.onNodeWithText("A4 yap").performClick()
        shown("hedef:a4:[3]")

        tap("A4")
        shown("hedef:a4:[]")
        tap("Defter")
        shown(ALL)
        tap("A4")

        shown("hedef:a4:[]")
    }

    @Test
    fun backFromTopicNotebookReturnsToMapThenHome() {
        show()
        openTopicFromMap()

        back()
        shown(TOPIC_MAP)
        back()

        shown("A4 hazırla")
    }
}
