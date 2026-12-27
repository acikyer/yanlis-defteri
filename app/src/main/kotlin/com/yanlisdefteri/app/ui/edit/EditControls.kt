package com.yanlisdefteri.app.ui.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val TOOL_COUNT = 5

@Composable
internal fun QualityInfo(
    state: EditUiState.Ready,
    onEvent: (EditEvent) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        // Başarısız önizlemede eldeki dpi eski ayara aittir.
        state.preview?.takeUnless { state.previewFailed }?.let { QualityLine(it.dpi) }
        Text(
            stringResource(description(state)),
            style = AppTheme.typography.bodyMedium,
            color = AppTheme.colors.muted,
        )
        if (state.settings.useOriginal && !state.source.automaticSettings.useOriginal) {
            AppButton(
                text = stringResource(R.string.edit_restore_automatic),
                onClick = { onEvent(EditEvent.RestoreAutomatic) },
                modifier = Modifier.fillMaxWidth(),
                kind = ButtonKind.TONAL,
                enabled = !state.locked,
            )
        }
    }
}

private fun description(state: EditUiState.Ready): Int {
    val automatic = state.source.automaticSettings
    return when {
        state.settings.useOriginal -> R.string.edit_info_original
        state.settings != automatic -> if (state.dirty) R.string.edit_info_changed else R.string.edit_info_manual
        !state.source.aiAdjusted -> R.string.edit_info_automatic
        automatic.shadow > 0 -> R.string.edit_info_ai_shadow
        else -> R.string.edit_info_ai
    }
}

@Composable
private fun QualityLine(dpi: Int) {
    val colors = AppTheme.colors
    val quality = printQuality(dpi)
    val (text, color) =
        when (quality) {
            PrintQuality.READY -> R.string.edit_quality_ready to colors.success
            PrintQuality.SOFT -> R.string.edit_quality_soft to colors.ink
            PrintQuality.POOR -> R.string.edit_quality_poor to colors.danger
        }
    val background = if (quality == PrintQuality.SOFT) colors.warningSurface else Color.Transparent
    Row(
        Modifier
            .background(background, RoundedCornerShape(10.dp))
            .padding(horizontal = if (quality == PrintQuality.SOFT) 10.dp else 0.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val icon = if (quality == PrintQuality.READY) AppIcons.Check else AppIcons.Print
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = color)
        Text(stringResource(text, dpi), color = color, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun ToolRow(
    state: EditUiState.Ready,
    onEvent: (EditEvent) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
        val minWidth = maxWidth / TOOL_COUNT
        Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup()) {
            val item = Modifier.widthIn(min = minWidth)
            ToolButton(
                AppIcons.Crop,
                R.string.edit_tool_crop,
                false,
                item.clickable(enabled = !state.locked, role = Role.Button) { onEvent(EditEvent.Crop) },
            )
            EditTool.entries.forEach { tool ->
                val selected = state.tool == tool
                val turned = turnedDescription(state.settings.quarterTurns).takeIf { tool == EditTool.ROTATE }
                ToolButton(
                    tool.icon(),
                    tool.label(),
                    selected,
                    item
                        .selectable(selected = selected, enabled = !state.locked, role = Role.Tab) {
                            onEvent(EditEvent.SelectTool(tool))
                        }.semantics { if (turned != null) stateDescription = turned },
                )
            }
        }
    }
}

private fun EditTool.icon(): ImageVector =
    when (this) {
        EditTool.ROTATE -> AppIcons.Rotate
        EditTool.SHADOW -> AppIcons.Brightness
        EditTool.SHARPNESS -> AppIcons.Sharpen
        EditTool.PEN -> AppIcons.Pen
    }

internal fun EditTool.label(): Int =
    when (this) {
        EditTool.ROTATE -> R.string.edit_tool_rotate
        EditTool.SHADOW -> R.string.edit_tool_shadow
        EditTool.SHARPNESS -> R.string.edit_tool_sharpness
        EditTool.PEN -> R.string.edit_tool_pen
    }

@Composable
private fun ToolButton(
    icon: ImageVector,
    label: Int,
    selected: Boolean,
    modifier: Modifier,
) {
    val colors = AppTheme.colors
    Column(
        modifier.padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            Modifier.size(50.dp).background(if (selected) colors.brand else colors.tint, RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.Center,
        ) {
            val tint = if (selected) colors.onBrand else colors.onTint
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = tint)
        }
        Text(
            stringResource(label),
            style = AppTheme.typography.bodySmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.accent else colors.ink,
            textAlign = TextAlign.Center,
        )
    }
}
