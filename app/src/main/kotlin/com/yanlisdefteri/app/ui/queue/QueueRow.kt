package com.yanlisdefteri.app.ui.queue

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.capture.QueueItem
import com.yanlisdefteri.app.capture.QueueStatus
import com.yanlisdefteri.app.capture.QueueStep
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

/** Fotoğraf satırı: küçük görsel, iki satır yazı ve sağda simge ya da eylem. */
@Composable
internal fun PhotoRow(
    item: QueueItem,
    title: String,
    status: String,
    modifier: Modifier = Modifier,
    statusColor: Color = AppTheme.colors.muted,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier =
            modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .bottomLine(AppTheme.colors.line)
                .heightIn(min = 66.dp)
                .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PhotoThumbnail(item.image)
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium, color = AppTheme.colors.ink)
            Text(status, style = AppTheme.typography.bodyMedium, color = statusColor)
        }
        trailing()
    }
}

@Composable
internal fun QueueRow(
    item: QueueItem,
    number: Int,
    retrying: Boolean,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
) {
    val opens = item.status == QueueStatus.READY || item.status == QueueStatus.RETAKE
    val rowModifier =
        if (opens) Modifier.clickable(role = Role.Button, onClick = onOpen) else Modifier.semantics(mergeDescendants = true) {}
    val red = item.status == QueueStatus.RETAKE || item.status == QueueStatus.FAILED
    PhotoRow(
        item = item,
        title = stringResource(R.string.queue_photo, number),
        status = stringResource(item.statusLabel),
        modifier = rowModifier,
        statusColor = if (red) AppTheme.colors.danger else AppTheme.colors.muted,
    ) {
        if (item.status == QueueStatus.FAILED) {
            TextButton(onClick = onRetry, enabled = !retrying, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.queue_retry), style = AppTheme.typography.titleSmall)
            }
        } else {
            StatusIcon(item.status)
        }
    }
}

@Composable
private fun StatusIcon(status: QueueStatus) {
    val colors = AppTheme.colors
    val (icon: ImageVector, tint: Color) =
        when (status) {
            QueueStatus.READY -> AppIcons.Check to colors.success
            QueueStatus.RETAKE, QueueStatus.FAILED -> AppIcons.Camera to colors.danger
            QueueStatus.PROCESSING -> AppIcons.Brightness to colors.accent
            QueueStatus.QUEUED, QueueStatus.LABEL_PENDING -> AppIcons.Clock to colors.muted
        }
    Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp), tint = tint)
}

private val QueueItem.statusLabel: Int
    get() =
        step?.takeIf { status == QueueStatus.PROCESSING }?.label ?: status.label

private val QueueStep.label: Int
    get() =
        when (this) {
            QueueStep.MEASURING -> R.string.queue_step_measuring
            QueueStep.ANALYZING -> R.string.queue_step_analyzing
            QueueStep.CROPPING -> R.string.queue_step_cropping
            QueueStep.STRAIGHTENING -> R.string.queue_step_straightening
            QueueStep.CHECKING -> R.string.queue_step_checking
            QueueStep.SAVING -> R.string.queue_step_saving
        }

private val QueueStatus.label: Int
    get() =
        when (this) {
            QueueStatus.QUEUED -> R.string.queue_status_queued
            QueueStatus.PROCESSING -> R.string.queue_status_processing
            QueueStatus.READY -> R.string.queue_status_ready
            QueueStatus.LABEL_PENDING -> R.string.queue_status_label_pending
            QueueStatus.RETAKE -> R.string.queue_status_retake
            QueueStatus.FAILED -> R.string.queue_status_failed
        }
