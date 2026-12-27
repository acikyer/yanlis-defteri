package com.yanlisdefteri.app.ui.edit

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.lifecycle.SavedStateHandle
import org.junit.Rule

abstract class CropScreenFixture {
    @get:Rule
    val compose = createComposeRule()

    protected val gateway = FakeEditGateway()
    protected val events = mutableListOf<String>()
    protected val host = TestHost()
    protected lateinit var viewModel: CropViewModel

    protected fun show(questionId: String? = null) {
        viewModel = CropViewModel(gateway, "7", questionId, SavedStateHandle())
        compose.setContent {
            host.Content {
                CropDestination(viewModel, { events += "close" }, { events += "split" })
            }
        }
        compose.waitForIdle()
    }

    protected fun draft() = (viewModel.state.value as CropUiState.Ready).draft

    protected fun frame(number: Int) = compose.onNodeWithContentDescription("$number. çerçeve")

    protected fun dragBottomRight(
        number: Int,
        dx: Float,
        dy: Float,
    ) {
        frame(number).performTouchInput {
            val corner = bottomRight
            swipe(corner, corner.copy(x = corner.x + dx, y = corner.y + dy))
        }
        compose.waitForIdle()
    }
}
