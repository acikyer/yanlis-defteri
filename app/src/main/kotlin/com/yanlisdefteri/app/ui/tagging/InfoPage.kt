package com.yanlisdefteri.app.ui.tagging

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.ConfirmDialog
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.results.DuplicateBanner

private const val LOCKED_ALPHA = 0.5f

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.InfoPage(
    state: TaggingUiState,
    onEvent: (TaggingEvent) -> Unit,
    exits: TaggingExits,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    TopHeader(stringResource(R.string.tagging_info_title), onBack = exits.onBack) {
        AppIconButton(AppIcons.Share, stringResource(R.string.tagging_share), exits.onShare)
    }
    // Kaydedilirken ya da silinirken alanlar pasiftir.
    val editable = !state.busy.saving && !state.busy.deleting && !state.finished
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
    ) {
        Column(Modifier.alpha(if (editable) 1f else LOCKED_ALPHA)) {
            if (state.info.duplicateInNotebook) {
                DuplicateBanner(
                    title = stringResource(R.string.tagging_duplicate),
                    enabled = editable,
                    onClick = exits.onDuplicate,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }
            QuestionSummary(state, exits.onEditImage, editable)
            TagRows(state, { onEvent(TaggingEvent.OpenPage(it)) }, editable)
            SectionTitle(stringResource(R.string.tagging_reason_title), InfoField.MISTAKE_REASON in state.review)
            ReasonChips(setOfNotNull(state.tags.mistakeReason), { onEvent(TaggingEvent.ToggleReason(it)) }, editable)
            // Yan yana sığmayan dar ekranda alt alta geçer.
            FlowRow(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 2,
            ) {
                // Metni iki satıra bölünen düğmenin yanındaki de aynı yükseklikte olsun.
                val slot = Modifier.weight(1f).widthIn(min = 140.dp).fillMaxRowHeight()
                AskTeacherButton(state.askTeacher, { onEvent(TaggingEvent.ToggleAskTeacher) }, editable, slot)
                SolutionSection(state, onEvent, exits, slot)
            }
        }
        AppButton(
            text = stringResource(R.string.tagging_delete),
            onClick = { confirmDelete = true },
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            kind = ButtonKind.OUTLINED,
            enabled = !state.busy.writing,
        )
    }
    SaveBar(state, onEvent)
    if (confirmDelete) {
        DeleteDialog(
            onConfirm = {
                confirmDelete = false
                onEvent(TaggingEvent.Delete)
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun DeleteDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ConfirmDialog(
        title = stringResource(R.string.tagging_delete_title),
        message = stringResource(R.string.tagging_delete_message),
        confirmText = stringResource(R.string.tagging_delete_confirm),
        dismissText = stringResource(R.string.tagging_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        destructive = true,
    )
}

@Composable
private fun SaveBar(
    state: TaggingUiState,
    onEvent: (TaggingEvent) -> Unit,
) {
    BottomActionBar {
        state.solutionError?.let { SolutionFailure(it, onEvent) }
        ErrorText(state.error)
        AppButton(
            text = stringResource(R.string.tagging_save),
            onClick = { onEvent(TaggingEvent.Save) },
            modifier = Modifier.fillMaxWidth(),
            icon = AppIcons.Check,
            enabled = !state.busy.writing && !state.finished,
        )
    }
}

@Composable
private fun SolutionFailure(
    error: TaggingError,
    onEvent: (TaggingEvent) -> Unit,
) {
    ErrorText(error)
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (error != TaggingError.PHOTO_MISSING) {
            AppButton(
                text = stringResource(R.string.tagging_retry),
                onClick = { onEvent(TaggingEvent.RetrySolution) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
                kind = ButtonKind.OUTLINED,
            )
        }
        AppButton(
            text = stringResource(R.string.tagging_cancel),
            onClick = { onEvent(TaggingEvent.DropSolution) },
            modifier = Modifier.weight(1f).fillMaxHeight(),
            kind = ButtonKind.TONAL,
        )
    }
}
