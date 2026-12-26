package com.yanlisdefteri.app.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.settings.BackupError
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.ConfirmDialog
import com.yanlisdefteri.app.ui.components.ProgressBar
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
fun BackupDialogs(
    state: BackupUiState,
    onConfirmRestore: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    when (state) {
        BackupUiState.Idle -> {
            Unit
        }

        is BackupUiState.ConfirmRestore -> {
            ConfirmDialog(
                title = stringResource(R.string.backup_confirm_title),
                message = stringResource(R.string.backup_confirm_message),
                confirmText = stringResource(R.string.backup_confirm_action),
                dismissText = stringResource(R.string.backup_dismiss),
                onConfirm = onConfirmRestore,
                onDismiss = onDismiss,
                destructive = true,
            )
        }

        is BackupUiState.Running -> {
            ProgressDialog(state, onCancel)
        }

        BackupUiState.Cancelling -> {
            CancellingDialog()
        }

        is BackupUiState.Succeeded -> {
            val created = state.operation == BackupOperation.CREATE
            ResultDialog(
                title = if (created) R.string.backup_created_title else R.string.backup_restored_title,
                message = if (created) R.string.backup_created_message else R.string.backup_restored_message,
                onDismiss = onDismiss,
                warning = state.missingFiles.takeIf { it > 0 }?.let { stringResource(R.string.backup_missing_files, it) },
            )
        }

        is BackupUiState.Failed -> {
            val created = state.operation == BackupOperation.CREATE
            ResultDialog(
                title = if (created) R.string.backup_failed_title else R.string.restore_failed_title,
                message = errorMessage(state.error),
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun ProgressDialog(
    state: BackupUiState.Running,
    onCancel: () -> Unit,
) {
    val creating = state.operation == BackupOperation.CREATE
    // Geri yükleme yarıda kalamaz: geri tuşu da dışarı dokunma da kapatmaz.
    val properties = DialogProperties(dismissOnBackPress = creating, dismissOnClickOutside = false)
    DialogCard(onDismiss = onCancel, properties = properties) {
        DialogTitle(if (creating) R.string.backup_creating else R.string.backup_restoring)
        val label = if (creating) R.string.backup_creating_progress else R.string.backup_restoring_progress
        ProgressBar(state.progress, Modifier.padding(vertical = 8.dp), stringResource(label))
        if (creating) {
            AppButton(stringResource(R.string.backup_cancel), onCancel, Modifier.fillMaxWidth(), ButtonKind.TONAL)
        } else {
            DialogMessage(R.string.backup_restoring_hint)
        }
    }
}

@Composable
private fun CancellingDialog() {
    val properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    DialogCard(onDismiss = {}, properties = properties) {
        DialogTitle(R.string.backup_cancelling)
        DialogMessage(R.string.backup_cancelling_hint)
    }
}

@Composable
private fun ResultDialog(
    @StringRes title: Int,
    @StringRes message: Int,
    onDismiss: () -> Unit,
    warning: String? = null,
) {
    DialogCard(onDismiss) {
        DialogTitle(title)
        DialogMessage(message)
        if (warning != null) {
            Text(warning, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.danger)
        }
        AppButton(stringResource(R.string.backup_ok), onDismiss, Modifier.fillMaxWidth().padding(top = 8.dp))
    }
}

@Composable
private fun DialogCard(
    onDismiss: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = properties) {
        Surface(shape = RoundedCornerShape(18.dp), color = AppTheme.colors.surface) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun DialogTitle(
    @StringRes title: Int,
) {
    Text(
        stringResource(title),
        Modifier.semantics { heading() },
        style = AppTheme.typography.titleLarge,
        color = AppTheme.colors.ink,
    )
}

@Composable
private fun DialogMessage(
    @StringRes message: Int,
) {
    Text(stringResource(message), style = AppTheme.typography.bodyMedium, color = AppTheme.colors.muted)
}

@StringRes
private fun errorMessage(error: BackupError): Int =
    when (error) {
        BackupError.NO_SPACE -> R.string.backup_error_space
        BackupError.UNREADABLE -> R.string.backup_error_unreadable
        BackupError.NOT_A_BACKUP -> R.string.backup_error_not_backup
        BackupError.CORRUPT -> R.string.backup_error_corrupt
        BackupError.NEWER_VERSION -> R.string.backup_error_newer
        BackupError.TOO_LARGE -> R.string.backup_error_too_large
    }
