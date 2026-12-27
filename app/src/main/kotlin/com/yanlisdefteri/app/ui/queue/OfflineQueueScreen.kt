package com.yanlisdefteri.app.ui.queue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.components.StatusBarIcons
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
fun OfflineQueueScreen(
    viewModel: OfflineQueueViewModel,
    onBack: () -> Unit,
    onLabelManually: (String) -> Unit,
    onOpenCamera: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    OfflineQueueContent(state, onBack, onLabelManually, onOpenCamera)
}

@Composable
fun OfflineQueueContent(
    state: OfflineQueueUiState,
    onBack: () -> Unit,
    onLabelManually: (String) -> Unit,
    onOpenCamera: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StatusBarIcons(darkIcons = false)
    Column(modifier.fillMaxSize()) {
        HeroStatusStrip()
        PendingList(state, onBack, Modifier.weight(1f))
        OfflineActions(state.labelQuestionId, onLabelManually, onOpenCamera)
    }
}

@Composable
private fun PendingList(
    state: OfflineQueueUiState,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    // Yükleme listenin içinde çizilirse kayıtlı kaydırma konumu kırpılır.
    val listState = rememberLazyListState()
    if (state.loading) {
        LoadingList(state, onBack, modifier)
    } else {
        LoadedList(state, listState, onBack, modifier)
    }
}

@Composable
private fun LoadingList(
    state: OfflineQueueUiState,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        OfflineHeader(state, onBack)
        Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    }
}

@Composable
private fun LoadedList(
    state: OfflineQueueUiState,
    listState: LazyListState,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    val words = DayWords(stringResource(R.string.queue_today), stringResource(R.string.queue_yesterday))
    LazyColumn(modifier.fillMaxWidth(), state = listState) {
        item(key = "header") { OfflineHeader(state, onBack) }
        if (state.pending.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = AppIcons.Check,
                    title = stringResource(R.string.queue_offline_empty_title),
                    message = stringResource(R.string.queue_offline_empty_message),
                    modifier = Modifier.padding(top = 48.dp),
                )
            }
        } else {
            item(key = "count") { PendingCount(state.pending.size) }
            items(state.pending, key = { it.questionId ?: it.photoId }) { item ->
                PhotoRow(
                    item = item,
                    title = formatAddedAt(item.addedAt, state.now, state.zone, words),
                    status = stringResource(R.string.queue_status_label_pending),
                    modifier = Modifier.semantics(mergeDescendants = true) {},
                ) {
                    Icon(AppIcons.Clock, contentDescription = null, Modifier.size(26.dp), tint = AppTheme.colors.muted)
                }
            }
        }
    }
}

@Composable
private fun OfflineHeader(
    state: OfflineQueueUiState,
    onBack: () -> Unit,
) {
    val color = AppTheme.colors.onHero
    // Bağlantı yoksa asıl neden odur; bekleyen kalmadıysa eski sorun gösterilmez.
    val reason = state.labelProblem.reasonRes().takeIf { state.online && state.pending.isNotEmpty() }
    val icon =
        when {
            reason != null -> AppIcons.Tag
            state.online -> AppIcons.Check
            else -> AppIcons.Offline
        }
    val title = reason ?: if (state.online) R.string.queue_online_title else R.string.queue_offline_title
    val message = if (reason == null) R.string.queue_offline_message else R.string.queue_problem_message
    HeroHeader(onBack) {
        Row(
            Modifier.padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(icon, contentDescription = null, Modifier.size(44.dp), color)
            Text(
                text = stringResource(title),
                style = AppTheme.typography.headlineLarge,
                color = color,
                modifier = Modifier.semantics { heading() },
            )
        }
        Text(stringResource(message), Modifier.padding(top = 16.dp), color)
    }
}

@Composable
private fun PendingCount(count: Int) {
    Text(
        text = stringResource(R.string.queue_offline_count, count),
        style = AppTheme.typography.titleLarge,
        color = AppTheme.colors.ink,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
    )
}

@Composable
private fun OfflineActions(
    questionId: String?,
    onLabelManually: (String) -> Unit,
    onOpenCamera: () -> Unit,
) {
    BottomActionBar {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppButton(
                text = stringResource(R.string.queue_label_manually),
                onClick = { questionId?.let(onLabelManually) },
                modifier = Modifier.weight(1f),
                kind = ButtonKind.TONAL,
                icon = AppIcons.Tag,
                enabled = questionId != null,
            )
            AppButton(
                text = stringResource(R.string.queue_take_photo),
                onClick = onOpenCamera,
                modifier = Modifier.weight(1f),
                icon = AppIcons.Camera,
            )
        }
    }
}
