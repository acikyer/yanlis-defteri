package com.yanlisdefteri.app.ui.paper

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.paper.PaperPdf
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.topLine
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import java.util.Locale

private const val BYTES_PER_MEGABYTE = 1_000_000.0
private const val SMALLEST_SHOWN = 0.1

private val turkish = Locale.forLanguageTag("tr-TR")

internal fun megabytes(bytes: Long): String = String.format(turkish, "%.1f", maxOf(bytes / BYTES_PER_MEGABYTE, SMALLEST_SHOWN))

/** Dosya bilgisi ve gönderme düğmeleri; sığmazsa kayar. */
@Composable
internal fun PreviewPanel(
    state: PreviewState,
    actions: PreviewActions,
    modifier: Modifier = Modifier,
) {
    val ready = state.content as? PreviewContent.Ready
    val enabled = ready != null && !state.saving
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .topLine(AppTheme.colors.line)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ready?.let { FileLine(it.pdf) }
        if (ready != null && ready.lowQualityCount > 0) {
            Notice(stringResource(R.string.paper_low_quality, ready.lowQualityCount), error = true)
        }
        if (ready != null && ready.pdf.shrunkCount > 0) {
            Notice(stringResource(R.string.paper_shrunk, ready.pdf.shrunkCount))
        }
        if (state.saving) Notice(stringResource(R.string.paper_saving))
        state.message?.let { Message(it) }
        (state.message as? PreviewMessage.PermissionDenied)?.let { PermissionAction(it, actions) }
        AppButton(
            text = stringResource(R.string.paper_send_whatsapp),
            onClick = actions.onWhatsApp,
            modifier = Modifier.fillMaxWidth(),
            icon = AppIcons.Share,
            enabled = enabled,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val button = Modifier.weight(1f)
            SmallAction(R.string.paper_print, AppIcons.Print, enabled, button, actions.onPrint)
            SmallAction(R.string.paper_save_pdf, AppIcons.Download, enabled, button) { actions.onSave(SaveKind.PDF) }
            SmallAction(R.string.paper_save_images, AppIcons.Picture, enabled, button) { actions.onSave(SaveKind.IMAGES) }
        }
    }
}

@Composable
private fun PermissionAction(
    denial: PreviewMessage.PermissionDenied,
    actions: PreviewActions,
) {
    AppButton(
        text = stringResource(if (denial.blocked) R.string.paper_open_app_settings else R.string.paper_allow),
        onClick = { if (denial.blocked) actions.onOpenSettings() else actions.onSave(denial.kind) },
        modifier = Modifier.fillMaxWidth(),
        kind = ButtonKind.OUTLINED,
    )
}

@Composable
private fun FileLine(pdf: PaperPdf) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        val style = AppTheme.typography.bodyMedium
        Text(pdf.displayName, style = style, color = AppTheme.colors.muted)
        Text(stringResource(R.string.paper_megabytes, megabytes(pdf.sizeBytes)), style = style, color = AppTheme.colors.muted)
    }
}

@Composable
private fun Message(message: PreviewMessage) {
    val text =
        when (message) {
            is PreviewMessage.Saved -> {
                if (message.kind == SaveKind.PDF) {
                    stringResource(R.string.paper_saved_pdf, message.location)
                } else {
                    stringResource(R.string.paper_saved_images, message.count, message.location)
                }
            }

            PreviewMessage.SaveFailed -> {
                stringResource(R.string.paper_export_failed)
            }

            PreviewMessage.ShareFailed -> {
                stringResource(R.string.paper_share_failed)
            }

            is PreviewMessage.PermissionDenied -> {
                stringResource(R.string.paper_permission_denied)
            }
        }
    Notice(text, error = message !is PreviewMessage.Saved)
}

@Composable
private fun SmallAction(
    label: Int,
    icon: ImageVector,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = tonalTextButtonColors(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(20.dp))
        Text(stringResource(label), style = AppTheme.typography.titleSmall, modifier = Modifier.align(Alignment.CenterVertically))
    }
}
