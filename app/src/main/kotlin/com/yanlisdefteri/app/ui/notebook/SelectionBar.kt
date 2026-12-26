package com.yanlisdefteri.app.ui.notebook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
    // Büyük yazıda düğmeler ikinci satıra geçer.
    FlowRow(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .background(colors.inverse, RoundedCornerShape(18.dp))
                .padding(start = 4.dp, end = 7.dp, top = 7.dp, bottom = 7.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIconButton(
                AppIcons.Close,
                stringResource(R.string.notebook_selection_close),
                actions.onClearSelection,
                tint = colors.onInverse,
            )
            Text(
                text = stringResource(R.string.notebook_selected, selection.size),
                style = AppTheme.typography.titleSmall,
                color = colors.onInverse,
            )
        }
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = actions.onTag,
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
            ) {
                Text(stringResource(R.string.notebook_tag), style = AppTheme.typography.titleSmall, color = colors.onInverse)
            }
            AppButton(stringResource(R.string.notebook_make_a4), { actions.onMakeA4(selection) }, kind = a4Kind)
        }
    }
}
