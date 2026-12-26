package com.yanlisdefteri.app.review

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.SavedStateHandle
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Rule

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
        reviewCard("1", "Olasılık", withSolution = true, lastResult = LastResult(false, TEST_DAY.minusDays(2)))
}
