package com.yanlisdefteri.app.review

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed

/** Geri, düğme ve kayıt sonucu aynı anda gelse de yalnız bu ekran, bir kez kapanır. */
@Composable
private fun rememberSingleClose(onClose: () -> Unit): () -> Unit {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latest by rememberUpdatedState(onClose)
    var closed by remember { mutableStateOf(false) }
    return {
        if (!closed && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            closed = true
            latest()
        }
    }
}

@Composable
fun CardReviewDestination(
    viewModel: CardReviewViewModel,
    onHome: (() -> Unit)? = null,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose {}
    }
    CardReviewScreen(
        state = state,
        actions =
            ReviewActions(
                onClose = rememberSingleClose(onClose),
                onHome = rememberSingleClose(onHome ?: onClose),
                onMark = viewModel::mark,
                onTurn = viewModel::turn,
                onRetry = viewModel::retry,
                onContinue = viewModel::continueSession,
            ),
    )
}

private class ReminderPermission(
    val blocked: Boolean,
    val onToggle: (Boolean) -> Unit,
    val onSave: () -> Unit,
    val openSettings: () -> Unit,
)

@Composable
private fun rememberReminderPermission(
    viewModel: ReviewSettingsViewModel,
    reminderEnabled: Boolean,
    access: @Composable ((Boolean) -> Unit) -> NotificationAccess,
): ReminderPermission {
    var denied by rememberSaveable { mutableStateOf(false) }
    var askedOnSave by rememberSaveable { mutableStateOf(false) }
    var savePending by rememberSaveable { mutableStateOf(false) }
    val notifications =
        access { granted ->
            denied = !granted
            if (!savePending) {
                viewModel.setReminderEnabled(granted)
            } else if (granted) {
                viewModel.save()
            }
            savePending = false
        }
    return ReminderPermission(
        blocked = !notifications.allowed && (denied || reminderEnabled),
        onToggle = { enabled ->
            if (enabled) {
                notifications.request()
            } else {
                denied = false
                viewModel.setReminderEnabled(false)
            }
        },
        onSave = {
            // Yalnız bir kez sorulur; reddeden ikinci Kaydet ile ayarı yine saklayabilir.
            if (reminderEnabled && notifications.permissionMissing && !askedOnSave) {
                askedOnSave = true
                savePending = true
                notifications.request()
            } else {
                viewModel.save()
            }
        },
        openSettings = notifications.openSettings,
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
    val editing = state as? ReviewSettingsState.Editing
    val permission = rememberReminderPermission(viewModel, editing?.draft?.reminderEnabled == true, access)
    val close = rememberSingleClose(onClose)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(editing?.saved) {
        // Arka plandayken biten kayıt dönüşte kapatır; Geri ile çıkılmış ekran hiç kapatmaz.
        if (editing?.saved == true) lifecycle.withResumed { close() }
    }
    ReviewSettingsScreen(
        state = state,
        intervalDays = intervalDays,
        notificationBlocked = permission.blocked,
        actions =
            ReviewSettingsActions(
                onBack = close,
                onGoal = viewModel::setGoal,
                onReminderToggle = permission.onToggle,
                onTime = viewModel::setReminderTime,
                onOpenNotificationSettings = permission.openSettings,
                onSave = permission.onSave,
                onRetry = viewModel::retry,
            ),
    )
}
