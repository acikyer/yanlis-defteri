package com.yanlisdefteri.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
fun Stepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
    valueText: String = value.toString(),
    step: Int = 1,
) {
    val colors = AppTheme.colors
    val buttonModifier = Modifier.background(colors.tint, RoundedCornerShape(12.dp))
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        AppIconButton(
            icon = AppIcons.Minus,
            contentDescription = stringResource(R.string.action_decrease),
            onClick = { onValueChange((value - step).coerceIn(range)) },
            modifier = buttonModifier,
            tint = if (value > range.first) colors.onTint else colors.checkBorder,
            enabled = value > range.first,
        )
        Text(
            text = valueText,
            modifier = Modifier.widthIn(min = 74.dp),
            style = AppTheme.typography.titleMedium,
            fontSize = 20.sp,
            textAlign = TextAlign.Center,
            color = colors.ink,
        )
        AppIconButton(
            icon = AppIcons.Plus,
            contentDescription = stringResource(R.string.action_increase),
            onClick = { onValueChange((value + step).coerceIn(range)) },
            modifier = buttonModifier,
            tint = if (value < range.last) colors.onTint else colors.checkBorder,
            enabled = value < range.last,
        )
    }
}
