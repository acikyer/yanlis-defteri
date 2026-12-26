package com.yanlisdefteri.app.ui.tagging

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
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
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
    ) {
        QuestionSummary(state)
        TagRows(state, { onEvent(TaggingEvent.OpenPage(it)) })
        SectionTitle(stringResource(R.string.tagging_reason_title), TagField.MISTAKE_REASON in state.review)
        MistakeReasonChips(setOfNotNull(state.tags.mistakeReason), { onEvent(TaggingEvent.ToggleReason(it)) })
        // Yan yana sığmayan dar ekranda alt alta geçer.
        FlowRow(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            maxItemsInEachRow = 2,
        ) {
            val slot = Modifier.weight(1f).widthIn(min = 140.dp)
            AskTeacherButton(state.askTeacher, { onEvent(TaggingEvent.ToggleAskTeacher) }, slot)
            SolutionSection(state, onEvent, exits, slot)
        }
        AppButton(
            text = stringResource(R.string.tagging_delete),
            onClick = { confirmDelete = true },
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            kind = ButtonKind.OUTLINED,
            enabled = !state.busy.writing,
        )
    }
    BottomActionBar {
        ErrorText(state.error)
        AppButton(
            text = stringResource(R.string.tagging_save),
            onClick = { onEvent(TaggingEvent.Save) },
            modifier = Modifier.fillMaxWidth(),
            icon = AppIcons.Check,
            enabled = !state.busy.writing && !state.finished,
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.tagging_delete_title),
            message = stringResource(R.string.tagging_delete_message),
            confirmText = stringResource(R.string.tagging_delete_confirm),
            dismissText = stringResource(R.string.tagging_cancel),
            onConfirm = {
                confirmDelete = false
                onEvent(TaggingEvent.Delete)
            },
            onDismiss = { confirmDelete = false },
            destructive = true,
        )
    }
}
