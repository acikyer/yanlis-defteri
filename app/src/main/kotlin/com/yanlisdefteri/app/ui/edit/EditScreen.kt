package com.yanlisdefteri.app.ui.edit

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.ConfirmDialog
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private val MinImageHeight = 220.dp
private val ControlsHeight = 290.dp

@Composable
fun EditScreen(
    state: EditUiState,
    onEvent: (EditEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ready = state as? EditUiState.Ready
    Column(modifier.fillMaxSize()) {
        TopHeader(stringResource(R.string.edit_title), onBack = { onEvent(EditEvent.Back) }) {
            val enabled = ready != null && !ready.saving && !ready.settings.useOriginal
            AppIconButton(
                icon = AppIcons.Undo,
                contentDescription = stringResource(R.string.edit_show_original),
                onClick = { onEvent(EditEvent.ShowOriginal) },
                tint = if (enabled) AppTheme.colors.ink else AppTheme.colors.checkBorder,
                enabled = enabled,
            )
        }
        when (state) {
            EditUiState.Loading -> {
                LoadingBox()
            }

            EditUiState.Missing -> {
                MessageBox(stringResource(R.string.edit_missing_title), stringResource(R.string.edit_missing_message))
            }

            EditUiState.Failed -> {
                MessageBox(
                    stringResource(R.string.edit_failed_title),
                    stringResource(R.string.edit_failed_message),
                    onRetry = { onEvent(EditEvent.Retry) },
                )
            }

            is EditUiState.Ready -> {
                EditContent(state, onEvent)
            }
        }
    }
    if (ready?.confirmDiscard == true) DiscardDialog(onEvent)
}

@Composable
private fun EditContent(
    state: EditUiState.Ready,
    onEvent: (EditEvent) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val imageHeight = max(MinImageHeight, maxHeight - ControlsHeight * LocalDensity.current.fontScale)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                BeforeAfter(state, onEvent, Modifier.fillMaxWidth().height(imageHeight))
                QualityInfo(state, onEvent)
                ToolRow(state, onEvent)
                ToolSetting(state, onEvent)
            }
        }
        BottomActionBar {
            if (state.saveFailed) {
                Text(
                    stringResource(R.string.edit_save_failed),
                    style = AppTheme.typography.bodyMedium,
                    color = AppTheme.colors.danger,
                )
            }
            AppButton(
                text = stringResource(if (state.saving) R.string.edit_saving else R.string.edit_done),
                onClick = { onEvent(EditEvent.Save) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.saving,
            )
        }
    }
}

@Composable
private fun DiscardDialog(onEvent: (EditEvent) -> Unit) {
    ConfirmDialog(
        title = stringResource(R.string.edit_discard_title),
        message = stringResource(R.string.edit_discard_message),
        confirmText = stringResource(R.string.edit_discard_confirm),
        dismissText = stringResource(R.string.edit_discard_dismiss),
        onConfirm = { onEvent(EditEvent.Discard) },
        onDismiss = { onEvent(EditEvent.DismissDiscard) },
        destructive = true,
    )
}
