package com.yanlisdefteri.app.ui.results

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.LocalImage
import com.yanlisdefteri.app.ui.components.topLine
import com.yanlisdefteri.app.ui.theme.AppTheme

/** Yazı ölçeğine bölünmüş genişlik bundan darsa "Yeniden çek" alt satıra iner. */
internal val INLINE_RETAKE_WIDTH = 300.dp

internal fun LazyListScope.failedSection(
    failed: List<FailedPhoto>,
    busyPhotoIds: Set<Long>,
    inlineRetake: Boolean,
    actions: ResultsActions,
) {
    if (failed.isEmpty()) return
    item(key = "failed-title") { SectionTitle(stringResource(R.string.results_failed_title, failed.size)) }
    items(failed, key = { "failed-${it.photoId}" }) { photo ->
        FailedRow(photo, photo.photoId in busyPhotoIds, inlineRetake, actions)
    }
}

@Composable
private fun FailedRow(
    photo: FailedPhoto,
    busy: Boolean,
    inlineRetake: Boolean,
    actions: ResultsActions,
) {
    val readable = photo.reason != FailureReason.UNREADABLE_FILE
    Column(
        Modifier.fillMaxWidth().topLine(AppTheme.colors.line).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            val shape = RoundedCornerShape(6.dp)
            LocalImage(
                photo.imagePath,
                Modifier.size(width = 62.dp, height = 70.dp).clip(shape).border(1.dp, AppTheme.colors.line, shape),
            )
            Column(Modifier.weight(1f)) {
                Text(stringResource(photo.reason.title), style = AppTheme.typography.titleMedium, color = AppTheme.colors.ink)
                Text(
                    stringResource(photo.reason.description),
                    style = AppTheme.typography.bodyMedium,
                    color = AppTheme.colors.muted,
                )
            }
            if (inlineRetake) RetakeButton(!busy) { actions.onRetake(photo.photoId) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            if (!inlineRetake) RetakeButton(!busy) { actions.onRetake(photo.photoId) }
            if (readable) {
                LinkButton(stringResource(R.string.results_keep_anyway), !busy) { actions.onKeepAnyway(photo.photoId) }
                LinkButton(stringResource(R.string.results_split), !busy) { actions.onSplit(photo.photoId) }
            }
        }
    }
}

@Composable
private fun RetakeButton(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    AppButton(stringResource(R.string.results_retake), onClick, kind = ButtonKind.DANGER, enabled = enabled)
}

@Composable
private fun LinkButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(text, style = AppTheme.typography.titleSmall, textDecoration = TextDecoration.Underline)
    }
}
