package com.yanlisdefteri.app.ui.notebook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val DARK_LUMINANCE = 0.5f

@Composable
fun SelectionBar(
    selection: List<Long>,
    actions: NotebookActions,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    // Koyu temada çubuk açık renk olur; beyaz düğme üzerinde kaybolur.
    val a4Kind = if (colors.inverse.luminance() < DARK_LUMINANCE) ButtonKind.LIGHT else ButtonKind.PRIMARY
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .background(colors.inverse, RoundedCornerShape(18.dp))
            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.notebook_selected, selection.size),
                style = AppTheme.typography.titleMedium,
                color = colors.onInverse,
                modifier = Modifier.weight(1f),
            )
            AppIconButton(
                AppIcons.Close,
                stringResource(R.string.notebook_selection_close),
                actions.onClearSelection,
                tint = colors.onInverse,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            BarTextButton(stringResource(R.string.notebook_select_all), actions.onSelectAll)
            BarTextButton(stringResource(R.string.notebook_tag), actions.onTag)
            AppButton(stringResource(R.string.notebook_make_a4), { actions.onMakeA4(selection) }, kind = a4Kind)
        }
    }
}

@Composable
private fun BarTextButton(
    text: String,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(text, style = AppTheme.typography.titleSmall, color = AppTheme.colors.onInverse)
    }
}
