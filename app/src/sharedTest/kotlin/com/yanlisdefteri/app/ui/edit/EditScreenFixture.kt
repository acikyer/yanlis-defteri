package com.yanlisdefteri.app.ui.edit

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.SavedStateHandle
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Rule

abstract class EditScreenFixture {
    @get:Rule
    val compose = createComposeRule()

    protected val gateway = FakeEditGateway()
    protected val events = mutableListOf<String>()

    protected fun show() {
        val viewModel = EditViewModel(gateway, 3, SavedStateHandle())
        compose.setContent {
            YanlisDefteriTheme {
                EditDestination(viewModel, { events += "back" }, { events += "crop $it" }, { events += "edited" })
            }
        }
        compose.waitForIdle()
    }

    protected fun tool(name: String) = compose.onNodeWithText(name).performScrollTo()

    protected fun setSlider(
        description: String,
        value: Float,
    ) {
        compose
            .onNodeWithContentDescription(description)
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(value) }
        compose.waitForIdle()
    }

    protected fun splitValue() =
        compose
            .onNodeWithContentDescription("Önce ve sonra")
            .fetchSemanticsNode()
            .config[SemanticsProperties.ProgressBarRangeInfo]
            .current
}
