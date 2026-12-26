package com.yanlisdefteri.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
fun CheckMark(
    checked: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(9.dp)
    val box = modifier.size(28.dp)
    Box(
        modifier = if (checked) box.background(colors.brand, shape) else box.border(2.dp, colors.checkBorder, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(AppIcons.Check, contentDescription = null, modifier = Modifier.size(19.dp), tint = colors.onBrand)
        }
    }
}

@Composable
fun CheckboxRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .bottomLine(AppTheme.colors.line)
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
                .heightIn(min = 52.dp)
                .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = AppTheme.colors.ink)
            if (subtitle != null) {
                Text(subtitle, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.muted)
            }
        }
        CheckMark(checked)
    }
}
