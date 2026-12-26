package com.yanlisdefteri.app.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.FakeHomeSource
import com.yanlisdefteri.app.testing.FakeNotebookSource
import com.yanlisdefteri.app.testing.TEST_CLOCK
import com.yanlisdefteri.app.testing.fullSummary
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppRootTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var requested by mutableStateOf(false)
    private var handled = 0
    private lateinit var controller: NavHostController

    private fun show(withDestinations: Boolean = true) {
        val dependencies = CaptureGraphHarness(compose).dependencies
        compose.setContent {
            controller = rememberNavController()
            YanlisDefteriTheme {
                AppRoot(
                    homeSource = FakeHomeSource(fullSummary),
                    notebookSource = FakeNotebookSource(),
                    clock = TEST_CLOCK,
                    capture = dependencies,
                    resultsRequested = requested,
                    onResultsHandled = {
                        handled++
                        requested = false
                    },
                    navController = controller,
                    destinations = if (withDestinations) testDestinations else { _ -> },
                )
            }
        }
    }

    private val testDestinations: NavGraphBuilder.(NavHostController) -> Unit = {
        composable<ResultsRoute> { Text("hedef:sonuclar") }
        composable<QuestionInfoRoute> { Text("hedef:soru:${it.toRoute<QuestionInfoRoute>().questionId}") }
    }

    @Test
    fun everyTabAndTheA4ButtonAreSafeInTheShippedGraph() {
        show(withDestinations = false)

        compose.onNodeWithText("A4 hazırla").performScrollTo().performClick()
        listOf("Defter", "Konular", "A4", "Ana ekran", "Defter", "A4", "Konular").forEach {
            compose.onNode(hasText(it) and isSelectable()).performClick()
            compose.waitForIdle()
        }

        compose.onNode(hasText("Defter") and isSelectable()).assertIsSelected()
    }

    @Test
    fun requestedResultsOpenOnce() {
        requested = true
        show()

        compose.onNodeWithText("hedef:sonuclar").assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, handled) }
    }

    @Test
    fun captureRoutesAreRegisteredInTheAppGraph() {
        show()

        compose.runOnUiThread { controller.openScreen(QueueRoute) }

        compose.onNodeWithText("Sırada fotoğraf yok").assertExists()
    }

    @Test
    fun unregisteredScreenIsNotOpenedAndDoesNotCrash() {
        show()

        compose.runOnUiThread { controller.openScreen(SettingsRoute) }

        compose.onNodeWithText("A4 hazırla").assertIsDisplayed()
    }
}
