package com.yanlisdefteri.app.ui.report

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.report.WeeklyReport
import com.yanlisdefteri.app.report.comparisonLabels
import com.yanlisdefteri.app.ui.theme.AppTheme

// En uzun çubuğun yanında sayıya yer kalmalı.
private const val LONGEST_BAR = 0.75f
private const val PREVIOUS_BAR_ALPHA = 0.45f

// Sıfırdan büyük sayı, çok büyük bir komşunun yanında da görünmeli.
private const val SHORTEST_BAR = 0.015f

private fun barFraction(
    value: Int,
    max: Int,
): Float = if (value <= 0) 0f else (LONGEST_BAR * value / max).coerceAtLeast(SHORTEST_BAR)

@Composable
internal fun ReportComparisons(
    report: WeeklyReport,
    weeksAgo: Int,
) {
    val labels = comparisonLabels(LocalResources.current, weeksAgo)
    Comparison(
        title = stringResource(R.string.report_new_mistakes),
        labels = labels,
        current = report.newMistakes,
        previous = report.previous?.newMistakes,
        color = AppTheme.colors.dangerFill,
    )
    Comparison(
        title = stringResource(R.string.report_solved_in_review),
        labels = labels,
        current = report.solvedInReview,
        previous = report.previous?.solvedInReview,
        color = AppTheme.colors.successFill,
    )
}

@Composable
private fun Comparison(
    title: String,
    labels: Pair<String, String>,
    current: Int,
    previous: Int?,
    color: Color,
) {
    val max = maxOf(current, previous ?: 0, 1)
    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold, color = AppTheme.colors.ink)
        Bar(labels.first, current, barFraction(current, max), color, strong = true)
        if (previous != null) {
            val muted = AppTheme.colors.checkBorder.copy(alpha = PREVIOUS_BAR_ALPHA)
            Bar(labels.second, previous, barFraction(previous, max), muted, strong = false)
        }
    }
}

@Composable
private fun Bar(
    label: String,
    value: Int,
    fraction: Float,
    color: Color,
    strong: Boolean,
) {
    val description = stringResource(R.string.report_bar_description, label, value)
    Row(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.width(104.dp),
            style = AppTheme.typography.bodyMedium,
            color = if (strong) AppTheme.colors.ink else AppTheme.colors.muted,
        )
        if (fraction > 0f) {
            Spacer(Modifier.weight(fraction).height(24.dp).background(color, RoundedCornerShape(5.dp)))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = value.toString(),
            fontSize = if (strong) 18.sp else 15.sp,
            fontWeight = if (strong) FontWeight.Bold else FontWeight.Medium,
            color = AppTheme.colors.ink,
        )
        Spacer(Modifier.weight(1f - fraction))
    }
}
