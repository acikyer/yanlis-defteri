package com.yanlisdefteri.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val MAX_LABEL_FONT_SCALE = 1.2f

/** Ortadaki ekleme düğmesi, öğeler ikiye bölünerek araya konur. */
@Composable
fun <T> BottomNavBar(
    items: List<BottomNavItem<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    // Beş eşit sütunda daha büyük yazı tek sözcüklü etiketi keser.
    val capped = Density(density.density, density.fontScale.coerceAtMost(MAX_LABEL_FONT_SCALE))
    CompositionLocalProvider(LocalDensity provides capped) {
        NavRow(items, selected, onSelect, onAdd, modifier)
    }
}

@Composable
private fun <T> NavRow(
    items: List<BottomNavItem<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier,
) {
    val label = stringResource(R.string.bottom_nav_label)
    val half = (items.size + 1) / 2
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(AppTheme.colors.background)
                .topLine(AppTheme.colors.line)
                .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 12.dp)
                .semantics { paneTitle = label },
        verticalAlignment = Alignment.Top,
    ) {
        items.take(half).forEach { NavEntry(it, it.key == selected, onSelect, Modifier.weight(1f)) }
        Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) { AddButton(onAdd) }
        items.drop(half).forEach { NavEntry(it, it.key == selected, onSelect, Modifier.weight(1f)) }
    }
}

@Composable
private fun <T> NavEntry(
    item: BottomNavItem<T>,
    selected: Boolean,
    onSelect: (T) -> Unit,
    modifier: Modifier,
) {
    val color = if (selected) AppTheme.colors.accent else AppTheme.colors.muted
    Column(
        modifier =
            modifier
                .selectable(selected = selected, role = Role.Tab) { onSelect(item.key) }
                .heightIn(min = 52.dp)
                .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(item.icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = color)
        Text(
            text = item.label,
            style = AppTheme.typography.bodySmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

@Composable
private fun AddButton(onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(58.dp).background(AppTheme.colors.brand, RoundedCornerShape(20.dp)),
    ) {
        Icon(
            imageVector = AppIcons.Plus,
            contentDescription = stringResource(R.string.bottom_nav_add),
            modifier = Modifier.size(28.dp),
            tint = AppTheme.colors.onBrand,
        )
    }
}
