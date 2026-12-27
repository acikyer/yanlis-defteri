package com.yanlisdefteri.app.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.CheckMark
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import kotlin.math.roundToInt

private const val QUARTER_DEGREES = 90

@Composable
internal fun ToolSetting(
    state: EditUiState.Ready,
    onEvent: (EditEvent) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
        if (state.tool == EditTool.PEN) {
            ErasePenRow(state, onEvent)
        } else {
            SliderSetting(state, onEvent)
        }
    }
}

@Composable
private fun ErasePenRow(
    state: EditUiState.Ready,
    onEvent: (EditEvent) -> Unit,
) {
    val checked = state.settings.erasePen
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = !state.locked, role = Role.Checkbox) {
                onEvent(EditEvent.SetErasePen(it))
            }.heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(stringResource(R.string.edit_erase_pen), Modifier.weight(1f), color = AppTheme.colors.ink)
        CheckMark(checked)
    }
}

@Composable
private fun SliderSetting(
    state: EditUiState.Ready,
    onEvent: (EditEvent) -> Unit,
) {
    val rotate = state.tool == EditTool.ROTATE
    val value = state.settings.valueOf(state.tool)
    val valueText =
        if (rotate) stringResource(R.string.edit_degrees, value.roundToInt()) else stringResource(strengthLabel(value))
    val description = stringResource(R.string.edit_setting, stringResource(state.tool.label()))
    if (rotate) {
        val turned = turnedDescription(state.settings.quarterTurns)
        AppButton(
            text = stringResource(R.string.edit_rotate_quarter),
            onClick = { onEvent(EditEvent.Rotate) },
            // Çeyrek tur yalnız görüntüde görünür; ekran okuyucu yönü buradan duyar.
            modifier = Modifier.fillMaxWidth().semantics { stateDescription = turned },
            kind = ButtonKind.TONAL,
            icon = AppIcons.Rotate,
            enabled = !state.locked,
        )
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(settingTitle(state.tool)), style = AppTheme.typography.bodyMedium, color = AppTheme.colors.ink)
        Text(valueText, style = AppTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = AppTheme.colors.ink)
    }
    Slider(
        value = value,
        onValueChange = { onEvent(EditEvent.SetValue(it)) },
        onValueChangeFinished = { onEvent(EditEvent.CommitValue) },
        valueRange = if (rotate) -MAX_TILT..MAX_TILT else 0f..MAX_STRENGTH.toFloat(),
        enabled = !state.locked,
        modifier =
            Modifier.semantics {
                contentDescription = description
                stateDescription = valueText
            },
    )
}

@Composable
internal fun turnedDescription(quarterTurns: Int): String = stringResource(R.string.edit_turned, quarterTurns * QUARTER_DEGREES)

private fun settingTitle(tool: EditTool): Int =
    when (tool) {
        EditTool.ROTATE -> R.string.edit_title_tilt
        EditTool.SHADOW -> R.string.edit_title_shadow
        EditTool.SHARPNESS -> R.string.edit_title_sharpness
        EditTool.PEN -> R.string.edit_erase_pen
    }

private fun strengthLabel(value: Float): Int =
    when (strengthOf(value.roundToInt())) {
        Strength.OFF -> R.string.edit_strength_off
        Strength.LIGHT -> R.string.edit_strength_light
        Strength.MEDIUM -> R.string.edit_strength_medium
        Strength.STRONG -> R.string.edit_strength_strong
    }
