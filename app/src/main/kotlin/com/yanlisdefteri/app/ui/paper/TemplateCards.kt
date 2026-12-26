package com.yanlisdefteri.app.ui.paper

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.paper.PaperTemplate
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val CARD_ASPECT = 70f / 99f

@Composable
internal fun TemplateCards(
    selected: PaperTemplate,
    onSelect: (PaperTemplate) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Büyük yazıda adlar harf harf bölünmesin diye kartlar alt satıra geçer.
    val large = LocalDensity.current.fontScale > LARGE_FONT
    FlowRow(
        modifier = modifier.widthIn(max = 400.dp).fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PaperTemplate.entries.forEach { template ->
            val width = if (large) Modifier.width(168.dp) else Modifier.weight(1f, fill = false)
            TemplateCard(template, template == selected, { onSelect(template) }, width)
        }
    }
}

@Composable
private fun TemplateCard(
    template: PaperTemplate,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier =
            modifier
                .widthIn(max = 168.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(
            Modifier
                .padding(top = 3.dp, bottom = 11.dp)
                .widthIn(max = 110.dp)
                .fillMaxWidth()
                .aspectRatio(CARD_ASPECT)
                .background(PaperColors.paper, shape)
                .border(if (selected) 3.dp else 1.dp, if (selected) colors.accent else PaperColors.border, shape),
        ) { drawTemplate(template) }
        Text(
            text = stringResource(template.label),
            style = AppTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.accent else colors.ink,
            textAlign = TextAlign.Center,
        )
    }
}

private val PaperTemplate.label: Int
    get() =
        when (this) {
            PaperTemplate.TWO_COLUMNS -> R.string.paper_template_two_columns
            PaperTemplate.SOLUTION_SPACE -> R.string.paper_template_solution_space
            PaperTemplate.CUT_CARDS -> R.string.paper_template_cut_cards
        }
