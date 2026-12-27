package com.yanlisdefteri.app.ui.results

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.ConfirmDialog
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.queue.reasonRes
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
fun ResultsScreen(
    state: ResultsUiState,
    actions: ResultsActions,
    modifier: Modifier = Modifier,
) {
    val snapshot = state.snapshot
    val loaded = !state.loading && state.loadError == null
    val empty = snapshot.drafts.isEmpty() && snapshot.failed.isEmpty() && snapshot.processingCount == 0
    val writing = state.saving || state.saved
    // Kayıt yarıda kalmasın diye sistem geri hareketi yutulur.
    BackHandler(enabled = writing) {}
    Column(modifier.fillMaxSize()) {
        ResultsHeader(
            title =
                if (loaded && !empty) {
                    stringResource(R.string.results_ready_title, snapshot.drafts.size)
                } else {
                    stringResource(R.string.results_title)
                },
            subtitle = if (loaded && snapshot.drafts.isNotEmpty()) stringResource(R.string.results_subtitle) else null,
            backEnabled = !writing,
            onBack = actions.onBack,
        )
        when {
            state.loading -> {
                LoadingState()
            }

            state.loadError != null -> {
                LoadErrorState(state.loadError, actions.onRetry)
            }

            empty -> {
                CenteredState {
                    EmptyState(
                        icon = AppIcons.Book,
                        title = stringResource(R.string.results_empty_title),
                        message = stringResource(R.string.results_empty_message),
                    )
                }
            }

            else -> {
                ResultsContent(state, actions)
            }
        }
    }
}

@Composable
private fun ColumnScope.ResultsContent(
    state: ResultsUiState,
    actions: ResultsActions,
) {
    val snapshot = state.snapshot
    val duplicates = snapshot.drafts.filter { it.duplicateOf != null }
    var confirming by rememberSaveable { mutableStateOf(false) }
    val saveAll = { keep: Boolean -> actions.onSave(snapshot.drafts.map { it.id }, keep) }
    val writing = state.saving || state.saved
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    ResultsList(state, actions, writing) { deleting = it }
    BottomActionBar {
        state.actionError?.let { ErrorText(it) }
        AppButton(
            text = stringResource(R.string.results_save, snapshot.drafts.size),
            onClick = { if (duplicates.isEmpty()) saveAll(false) else confirming = true },
            modifier = Modifier.fillMaxWidth(),
            icon = AppIcons.Check,
            enabled = snapshot.drafts.isNotEmpty() && !writing,
        )
    }
    deleting?.takeIf { id -> snapshot.failed.any { it.photoId == id } }?.let { id ->
        DeletePhotoDialog(
            onConfirm = {
                deleting = null
                actions.onDiscardPhoto(id)
            },
            onDismiss = { deleting = null },
        )
    }
    if (confirming && duplicates.isNotEmpty()) {
        DuplicateSaveDialog(
            count = duplicates.size,
            kind = twinKind(snapshot.drafts),
            onConfirm = {
                confirming = false
                saveAll(true)
            },
            onDismiss = { confirming = false },
        )
    }
}

@Composable
private fun ColumnScope.ResultsList(
    state: ResultsUiState,
    actions: ResultsActions,
    writing: Boolean,
    onDelete: (photoId: String) -> Unit,
) {
    val snapshot = state.snapshot
    val duplicates = snapshot.drafts.filter { it.duplicateOf != null }
    val busyPhotoIds = if (writing) snapshot.failed.map { it.photoId }.toSet() else state.busyPhotoIds
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale
        val width = maxWidth - 40.dp
        val columns = gridColumns(width, fontScale)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            questionGrid(snapshot.drafts, columns, !writing, actions.onEdit)
            val reason = snapshot.labelProblem.reasonRes()
            if (reason != null && snapshot.drafts.any { it.labelPending }) {
                item(key = "label-problem") { Note(stringResource(reason)) }
            }
            if (duplicates.isNotEmpty()) {
                item(key = "duplicate") {
                    val kind = twinKind(snapshot.drafts)
                    DuplicateRow(duplicates.size, kind, state.duplicateHint, state.today, !writing) {
                        actions.onDuplicate(duplicates.first().id)
                    }
                }
            }
            failedSection(snapshot.failed, busyPhotoIds, actions, onDelete)
            if (snapshot.processingCount > 0) {
                item(key = "processing") {
                    Note(stringResource(R.string.results_processing, snapshot.processingCount))
                }
            }
        }
    }
}

@Composable
private fun DuplicateSaveDialog(
    count: Int,
    kind: TwinKind,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ConfirmDialog(
        title = stringResource(R.string.results_confirm_title),
        message = stringResource(kind.confirm, count),
        confirmText = stringResource(R.string.results_confirm_add),
        dismissText = stringResource(R.string.results_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
private fun DeletePhotoDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ConfirmDialog(
        title = stringResource(R.string.results_delete_title),
        message = stringResource(R.string.results_delete_message),
        confirmText = stringResource(R.string.results_delete_confirm),
        dismissText = stringResource(R.string.results_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        destructive = true,
    )
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        style = AppTheme.typography.bodyMedium,
        color = AppTheme.colors.muted,
        modifier = Modifier.padding(top = 16.dp),
    )
}

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text = text,
        style = AppTheme.typography.titleLarge,
        color = AppTheme.colors.ink,
        modifier = Modifier.padding(top = 22.dp, bottom = 8.dp).semantics { heading() },
    )
}
