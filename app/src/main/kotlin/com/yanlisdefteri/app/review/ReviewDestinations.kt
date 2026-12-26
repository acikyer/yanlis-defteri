package com.yanlisdefteri.app.review

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed

@Composable
fun CardReviewDestination(
    viewModel: CardReviewViewModel,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Çift dokunuş ikinci bir ekranı da kapatmasın.
    val close = dropUnlessResumed(block = onClose)
    CardReviewScreen(
        state = state,
        actions =
            ReviewActions(
                onClose = close,
                onMark = viewModel::mark,
                onTurn = viewModel::turn,
                onRetry = viewModel::retry,
                onContinue = viewModel::continueSession,
            ),
    )
}

@Composable
fun ReviewSettingsDestination(
    viewModel: ReviewSettingsViewModel,
    intervalDays: List<Int>,
    onClose: () -> Unit,
    access: @Composable ((Boolean) -> Unit) -> NotificationAccess = { rememberNotificationAccess(it) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var denied by rememberSaveable { mutableStateOf(false) }
    val notifications =
        access { granted ->
            denied = !granted
            viewModel.setReminderEnabled(granted)
        }
    val editing = state as? ReviewSettingsState.Editing
    LaunchedEffect(editing?.saved) {
        if (editing?.saved == true) onClose()
    }
    val missing = !notifications.allowed && (denied || editing?.draft?.reminderEnabled == true)
    ReviewSettingsScreen(
        state = state,
        intervalDays = intervalDays,
        notificationBlocked = missing,
        actions =
            ReviewSettingsActions(
                onBack = dropUnlessResumed(block = onClose),
                onGoal = viewModel::setGoal,
                onReminderToggle = { enabled ->
                    if (enabled) {
                        notifications.request()
                    } else {
                        denied = false
                        viewModel.setReminderEnabled(false)
                    }
                },
                onTime = viewModel::setReminderTime,
                onOpenNotificationSettings = notifications.openSettings,
                onSave = viewModel::save,
                onRetry = viewModel::retry,
            ),
    )
}
