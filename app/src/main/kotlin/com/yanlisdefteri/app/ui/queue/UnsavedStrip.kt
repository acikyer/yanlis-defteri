package com.yanlisdefteri.app.ui.queue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.ConfirmDialog
import com.yanlisdefteri.app.ui.theme.AppTheme

/** Sıraya yazılamayan çekimler; sıra boşken de görünür. */
@Composable
internal fun UnsavedStrip(
    count: Int,
    actions: UnsavedActions,
) {
    if (count == 0) return
    var asking by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(AppTheme.colors.warningSurface)
                .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.queue_unsaved, count),
            color = AppTheme.colors.ink,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppButton(stringResource(R.string.queue_retry), actions.retry, Modifier.weight(1f))
            AppButton(stringResource(R.string.queue_unsaved_delete), { asking = true }, Modifier.weight(1f), ButtonKind.TONAL)
        }
    }
    if (asking) {
        ConfirmDialog(
            title = stringResource(R.string.queue_unsaved_delete_title),
            message = stringResource(R.string.queue_unsaved_delete_message, count),
            confirmText = stringResource(R.string.queue_unsaved_delete),
            dismissText = stringResource(R.string.queue_unsaved_cancel),
            onConfirm = {
                asking = false
                actions.delete()
            },
            onDismiss = { asking = false },
            destructive = true,
        )
    }
}
