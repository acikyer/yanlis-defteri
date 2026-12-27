package com.yanlisdefteri.app.ui.queue

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.components.StatusBarIcons
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.components.openNotificationSettings
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
fun QueueScreen(
    viewModel: QueueViewModel,
    onBack: () -> Unit,
    onAddPhotos: () -> Unit,
    onOpenResults: () -> Unit,
    onOpenOffline: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refreshNotifications() }
    LaunchedEffect(state.askNotification) {
        if (state.askNotification) {
            viewModel.onNotificationRequested()
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LifecycleResumeEffect(viewModel) {
        viewModel.onScreenResumed()
        onPauseOrDispose {}
    }
    val unsaved = UnsavedActions(viewModel::onRetryUnsaved, viewModel::onDeleteUnsaved)
    val context = LocalContext.current
    QueueContent(
        state,
        onBack,
        onAddPhotos,
        onOpenResults,
        onOpenOffline,
        viewModel::onRetry,
        unsaved = unsaved,
        onOpenSettings = { openNotificationSettings(context) },
    )
}

@Composable
fun QueueContent(
    state: QueueUiState,
    onBack: () -> Unit,
    onAddPhotos: () -> Unit,
    onOpenResults: () -> Unit,
    onOpenOffline: () -> Unit,
    onRetry: (String) -> Unit,
    modifier: Modifier = Modifier,
    unsaved: UnsavedActions = UnsavedActions(),
    onOpenSettings: () -> Unit = {},
) {
    // Soru şeridin içinde tutulmaz: şerit listeden kalkınca saklanan durum sonradan geri gelirdi.
    var asking by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.loading, state.unsavedCount) {
        if (!state.loading && state.unsavedCount == 0) asking = false
    }
    val stripActions = UnsavedActions(unsaved.retry) { asking = true }
    Column(modifier.fillMaxSize()) {
        when {
            state.loading -> {
                Loading(onBack)
            }

            state.items.isEmpty() -> {
                EmptyQueue(state.unsavedCount, stripActions, onBack, onAddPhotos)
            }

            else -> {
                StatusBarIcons(darkIcons = false)
                HeroStatusStrip()
                val exits = QueueExits(onBack, onOpenResults, onOpenOffline, onOpenSettings)
                QueueList(state, exits, onRetry, stripActions, Modifier.weight(1f))
                QueueActions(state, onAddPhotos, onOpenResults)
            }
        }
    }
    if (asking && state.unsavedCount > 0) {
        UnsavedDeleteDialog(
            count = state.unsavedCount,
            onConfirm = {
                asking = false
                unsaved.delete()
            },
            onDismiss = { asking = false },
        )
    }
}

private class QueueExits(
    val back: () -> Unit,
    val results: () -> Unit,
    val offline: () -> Unit,
    val settings: () -> Unit,
)

@Composable
private fun Loading(onBack: () -> Unit) {
    TopHeader(title = stringResource(R.string.queue_title_empty), onBack = onBack)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
private fun EmptyQueue(
    unsavedCount: Int,
    unsaved: UnsavedActions,
    onBack: () -> Unit,
    onAddPhotos: () -> Unit,
) {
    TopHeader(title = stringResource(R.string.queue_title_empty), onBack = onBack)
    // Kısa ekranda düğme ezilmesin diye başlığın altı kayar.
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        UnsavedStrip(unsavedCount, unsaved)
        EmptyState(
            icon = AppIcons.Picture,
            title = stringResource(R.string.queue_empty_title),
            message = stringResource(R.string.queue_empty_message),
            modifier = Modifier.padding(top = 48.dp),
        ) {
            AppButton(stringResource(R.string.queue_add), onAddPhotos, icon = AppIcons.Plus)
        }
    }
}

@Composable
private fun QueueList(
    state: QueueUiState,
    exits: QueueExits,
    onRetry: (String) -> Unit,
    unsaved: UnsavedActions,
    modifier: Modifier,
) {
    LazyColumn(modifier.fillMaxWidth()) {
        item(key = "header") { QueueHeader(state, exits.back, exits.settings) }
        if (state.unsavedCount > 0) {
            item(key = "unsaved") { UnsavedStrip(state.unsavedCount, unsaved) }
        }
        val reason = state.labelProblem.reasonRes()
        if (state.labelPendingCount > 0 && (!state.online || reason != null)) {
            item(key = "offline") { PendingStrip(state.labelPendingCount, reason.takeIf { state.online }, exits.offline) }
        }
        if (state.retryFailed) {
            item(key = "error") {
                Text(
                    text = stringResource(R.string.queue_retry_failed),
                    color = AppTheme.colors.danger,
                    modifier = Modifier.padding(20.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        itemsIndexed(state.items, key = { _, item -> item.photoId }) { index, item ->
            QueueRow(
                item = item,
                number = index + 1,
                retrying = item.photoId in state.retrying,
                onOpen = exits.results,
                onRetry = { onRetry(item.photoId) },
            )
        }
    }
}

@Composable
private fun PendingStrip(
    count: Int,
    @StringRes reason: Int?,
    onClick: () -> Unit,
) {
    val icon = if (reason == null) AppIcons.Offline else AppIcons.Tag
    val text = if (reason == null) stringResource(R.string.queue_offline_strip, count) else stringResource(reason)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(AppTheme.colors.warningSurface)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 52.dp)
                .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, Modifier.size(24.dp), tint = AppTheme.colors.ink)
        Text(text, Modifier.weight(1f), color = AppTheme.colors.ink)
        Icon(AppIcons.Next, contentDescription = null, Modifier.size(20.dp), tint = AppTheme.colors.ink)
    }
}

@Composable
private fun QueueActions(
    state: QueueUiState,
    onAddPhotos: () -> Unit,
    onOpenResults: () -> Unit,
) {
    BottomActionBar {
        if (state.allDone) {
            AppButton(stringResource(R.string.queue_results), onOpenResults, Modifier.fillMaxWidth())
        }
        AppButton(
            text = stringResource(R.string.queue_add),
            onClick = onAddPhotos,
            modifier = Modifier.fillMaxWidth(),
            kind = ButtonKind.TONAL,
            icon = AppIcons.Plus,
        )
    }
}
