package com.yanlisdefteri.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.ProgressBar
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

/** `onClick` yoksa satır yalnız bilgi verir ve düğme gibi görünmez. */
@Composable
internal fun HomeRow(
    title: String,
    leading: @Composable () -> Unit,
    onClick: (() -> Unit)?,
    subtitle: String? = null,
) {
    val action =
        if (onClick == null) {
            Modifier.semantics(mergeDescendants = true) {}
        } else {
            Modifier.clickable(role = Role.Button, onClick = onClick)
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .bottomLine(AppTheme.colors.line)
                .then(action)
                .heightIn(min = 68.dp)
                .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.widthIn(min = 64.dp), contentAlignment = Alignment.Center) { leading() }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppTheme.typography.titleMedium.copy(lineBreak = LineBreak.Heading),
                color = AppTheme.colors.ink,
            )
            if (subtitle != null) {
                Text(subtitle, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.muted)
            }
        }
        if (onClick != null) {
            Icon(AppIcons.Next, contentDescription = null, modifier = Modifier.size(22.dp), tint = AppTheme.colors.muted)
        }
    }
}

@Composable
internal fun RowIcon(
    icon: ImageVector,
    tint: Color,
) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp), tint = tint)
}

@Composable
internal fun ProcessingRow(
    progress: ProcessingProgress,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .bottomLine(AppTheme.colors.line)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.home_processing, progress.total),
                style = AppTheme.typography.titleSmall,
                color = AppTheme.colors.ink,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.home_processing_count, progress.done, progress.total),
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.muted,
            )
        }
        ProgressBar(progress.done.toFloat() / progress.total)
    }
}

/** Ana ekranın en belirgin eylemi: dolu marka rengi ve büyük dokunma alanı. */
@Composable
internal fun A4Button(
    savedCount: Int,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    Row(
        modifier =
            Modifier
                .padding(vertical = 12.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(colors.brand)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 84.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(AppIcons.Page, contentDescription = null, modifier = Modifier.size(40.dp), tint = colors.onBrand)
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.home_a4),
                style = AppTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.onBrand,
            )
            Text(
                text = stringResource(R.string.home_a4_count, savedCount),
                style = AppTheme.typography.bodyMedium,
                color = colors.onBrand,
            )
        }
        Icon(AppIcons.Next, contentDescription = null, modifier = Modifier.size(24.dp), tint = colors.onBrand)
    }
}
