package com.yanlisdefteri.app.review

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.SavedStateHandle
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Rule

abstract class ReviewSettingsTestBase {
    @get:Rule
    val compose = createComposeRule()

    protected val gateway = FakeSettingsGateway()
    protected var closed = 0
    protected var rescheduled = 0
    protected var allowed = true
    protected var grantOnRequest = true
    protected var requests = 0
    protected var openedSettings = 0

    protected fun model() = ReviewSettingsViewModel(SavedStateHandle(), gateway) { rescheduled++ }

    protected fun destination(viewModel: ReviewSettingsViewModel): @androidx.compose.runtime.Composable () -> Unit =
        {
            ReviewSettingsDestination(viewModel, listOf(1, 3, 7, 14, 30), { closed++ }) { onResult ->
                NotificationAccess(
                    allowed = allowed,
                    permissionMissing = !allowed,
                    request = {
                        requests++
                        allowed = grantOnRequest
                        onResult(grantOnRequest)
                    },
                    openSettings = { openedSettings++ },
                )
            }
        }

    protected fun show() {
        val content = destination(model())
        compose.setContent { YanlisDefteriTheme { content() } }
        waitFor("Günde")
    }

    protected fun waitFor(text: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
    }
}
