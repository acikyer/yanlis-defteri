package com.yanlisdefteri.app.review

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.review.reminder.ReviewDependencies
import com.yanlisdefteri.app.ui.navigation.CardReviewRoute
import com.yanlisdefteri.app.ui.navigation.ReviewSettingsRoute
import com.yanlisdefteri.app.testing.TEST_CLOCK
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewNavGraphTest {
    @get:Rule
    val compose = createComposeRule()

    private fun waitFor(text: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
    }

    private val dependencies =
        object : ReviewDependencies {
            override val reviewGateway = FakeReviewGateway(emptyList())
            override val reviewSettingsGateway = FakeSettingsGateway()
        }

    @Test
    fun bothRoutesOpenTheirScreens() {
        lateinit var controller: NavHostController
        compose.setContent {
            controller = rememberNavController()
            YanlisDefteriTheme {
                NavHost(controller, startDestination = CardReviewRoute) {
                    reviewGraph(dependencies, {}, listOf(1, 3), TEST_CLOCK, {})
                }
            }
        }
        waitFor("Bugün tekrar yok")

        compose.runOnIdle { controller.navigate(ReviewSettingsRoute) }

        waitFor("Günde")
        compose.onNodeWithText("Tekrar hedefi").assertExists()
    }
}
