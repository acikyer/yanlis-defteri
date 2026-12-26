package com.yanlisdefteri.app.review

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

abstract class CardReviewTestBase {
    @get:Rule
    val compose = createComposeRule()

    protected var closed = 0

    protected fun model(
        gateway: FakeReviewGateway,
        goal: Int = 10,
    ) = CardReviewViewModel(
        SavedStateHandle(),
        gateway,
        FakeSettingsGateway().apply { settings.value = settings.value.copy(dailyGoal = goal) },
    ) { TEST_DAY }

    protected fun show(
        gateway: FakeReviewGateway,
        goal: Int = 10,
    ) {
        val viewModel = model(gateway, goal)
        compose.setContent { YanlisDefteriTheme { CardReviewDestination(viewModel) { closed++ } } }
    }

    protected fun waitFor(text: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
    }

    protected fun imageShown(description: String): () -> Boolean =
        { compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty() }

    protected fun olasilik() =
        reviewCard(1, "Olasılık", withSolution = true, lastResult = LastResult(false, TEST_DAY.minusDays(2)))
}
