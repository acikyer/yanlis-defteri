package com.yanlisdefteri.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val DISABLED_ALPHA = 0.45f

/** Etiket, değer ve ilerleme oku. */
@Composable
fun ValueRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .bottomLine(AppTheme.colors.line)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = 54.dp)
                .padding(vertical = 8.dp)
                .alpha(if (enabled) 1f else DISABLED_ALPHA),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.width(104.dp), style = AppTheme.typography.bodyMedium, color = AppTheme.colors.muted)
        Text(value, Modifier.weight(1f), fontWeight = FontWeight.Medium, color = AppTheme.colors.ink)
        Chevron()
    }
}

@Composable
fun SettingRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .bottomLine(AppTheme.colors.line)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 64.dp)
                .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = AppTheme.colors.accent)
        Column(Modifier.weight(1f)) {
            Text(title, style = AppTheme.typography.titleMedium, color = AppTheme.colors.ink)
            if (subtitle != null) {
                Text(subtitle, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.muted)
            }
        }
        Chevron()
    }
}

@Composable
private fun Chevron() {
    Icon(AppIcons.Next, contentDescription = null, modifier = Modifier.size(20.dp), tint = AppTheme.colors.muted)
}
