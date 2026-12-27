package com.yanlisdefteri.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.ConfirmDialog
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
internal fun CorruptDatabaseNotice(
    copy: String,
    restored: Boolean,
    dismissFailed: Boolean,
    actions: HomeActions,
) {
    // Onay yalnız açıldığı kopya içindir; yeni kopya gelince pencere kapanır.
    var confirmingCopy by rememberSaveable { mutableStateOf<String?>(null) }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(18.dp),
        color = AppTheme.colors.surface,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(if (restored) R.string.home_corrupt_restored_message else R.string.home_corrupt_message),
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.ink,
            )
            if (dismissFailed) {
                Text(
                    stringResource(R.string.home_corrupt_delete_failed),
                    style = AppTheme.typography.bodyMedium,
                    color = AppTheme.colors.muted,
                )
            }
            if (!restored) {
                AppButton(stringResource(R.string.home_corrupt_restore), actions.onRestoreBackup, Modifier.fillMaxWidth())
            }
            AppButton(
                stringResource(R.string.home_corrupt_delete_copy),
                { confirmingCopy = copy },
                Modifier.fillMaxWidth(),
                ButtonKind.TONAL,
            )
        }
    }
    if (confirmingCopy == copy) {
        DeleteCopyDialog(
            onConfirm = {
                confirmingCopy = null
                actions.onDismissCorrupt(copy)
            },
            onDismiss = { confirmingCopy = null },
        )
    }
}

@Composable
private fun DeleteCopyDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ConfirmDialog(
        title = stringResource(R.string.home_corrupt_confirm_title),
        message = stringResource(R.string.home_corrupt_confirm_message),
        confirmText = stringResource(R.string.home_corrupt_delete),
        dismissText = stringResource(R.string.home_corrupt_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        destructive = true,
    )
}
