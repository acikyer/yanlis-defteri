package com.yanlisdefteri.app.review

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.review.reminder.ReviewDependencies
import com.yanlisdefteri.app.testing.StoredNotebook
import com.yanlisdefteri.app.ui.home.DataHomeSource
import com.yanlisdefteri.app.ui.navigation.AppNavHost
import com.yanlisdefteri.app.ui.notebook.DataNotebookSource
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_MS = 10_000L

@RunWith(AndroidJUnit4::class)
class ReviewFlowTest {
    @get:Rule
    val compose = createComposeRule()

    private val stored = StoredNotebook()
    private val dependencies =
        object : ReviewDependencies {
            override val reviewGateway = DataReviewGateway(stored.data, stored.curriculum, stored.clock, "Konu seçilmedi")
            override val reviewSettingsGateway = DataReviewSettingsGateway(stored.data.settings)
        }

    private fun waitFor(text: String) =
        compose.waitUntil(WAIT_MS) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun show() {
        val home = DataHomeSource(stored.data, stored.curriculum, stored.clock)
        val notebook = DataNotebookSource(stored.data, stored.curriculum)
        compose.setContent {
            val context = LocalContext.current
            YanlisDefteriTheme {
                AppNavHost(home, notebook, stored.clock, navController = rememberNavController()) { controller ->
                    dataReviewGraph(context, dependencies, stored.clock, {}) { controller.popBackStack() }
                }
            }
        }
    }

    @Test
    fun homeRowOpensCardModeAndSolvingChangesTheHomeCount() {
        runBlocking { stored.addQuestions(3) }
        stored.clock.now = stored.clock.now.plusSeconds(86_400)
        show()
        waitFor("Hedefin 10 soru, henüz başlamadın")
        compose.onNodeWithText("3", useUnmergedTree = true).assertExists()

        compose.onNodeWithText("Bugün tekrar edilecek").performScrollTo().performClick()
        waitFor("1 / 3")
        compose.onNodeWithText("Çözdüm").performClick()
        waitFor("2 / 3")
        compose.onNodeWithContentDescription("Kapat").performClick()

        waitFor("Hedefin 10 soru, 1 tanesi bitti")
        compose.onNodeWithText("2", useUnmergedTree = true).assertExists()
    }
}
