package com.yanlisdefteri.app.ui.report

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.report.relativeWeekLabel
import com.yanlisdefteri.app.report.weekRange
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import java.time.LocalDate

@Composable
fun ReportsScreen(
    state: ReportsUiState,
    onBack: () -> Unit,
    onOpen: (LocalDate) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        TopHeader(stringResource(R.string.report_list_title), onBack = onBack)
        when (state) {
            ReportsUiState.Loading -> {
                LoadingMessage()
            }

            ReportsUiState.Failed -> {
                LoadFailed(onRetry)
            }

            is ReportsUiState.Ready -> {
                if (state.items.isEmpty()) {
                    ScrollingMessage {
                        EmptyState(
                            icon = AppIcons.Chart,
                            title = stringResource(R.string.report_list_empty_title),
                            message = stringResource(R.string.report_list_empty_message),
                        )
                    }
                } else {
                    ReportList(state.items, onOpen)
                }
            }
        }
    }
}

@Composable
private fun ReportList(
    items: List<ReportListItem>,
    onOpen: (LocalDate) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp)) {
        item { ColumnTitles() }
        items(items, key = { it.report.weekStart.toEpochDay() }) { item -> ReportRow(item, onOpen) }
        item {
            Text(
                text = stringResource(R.string.report_list_hint),
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.muted,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        }
    }
}

@Composable
private fun ColumnTitles() {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .bottomLine(AppTheme.colors.line)
                .padding(top = 4.dp, bottom = 8.dp)
                .clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val style = AppTheme.typography.bodySmall
        Text(stringResource(R.string.report_column_week), Modifier.weight(1f), style = style, color = AppTheme.colors.muted)
        for (title in listOf(R.string.report_column_mistakes, R.string.report_column_solved)) {
            Text(
                stringResource(title),
                Modifier.widthIn(min = 58.dp),
                style = style,
                color = AppTheme.colors.muted,
                textAlign = TextAlign.Center,
            )
        }
        Box(Modifier.size(20.dp, 1.dp))
    }
}

@Composable
private fun ReportRow(
    item: ReportListItem,
    onOpen: (LocalDate) -> Unit,
) {
    val report = item.report
    val range = weekRange(report.weekStart, report.weekEnd, item.showYear)
    val relative = relativeWeekLabel(LocalResources.current, item.weeksAgo)
    val description =
        stringResource(R.string.report_row_description, range, relative, report.newMistakes, report.solvedInReview)
    val open = { onOpen(report.weekStart) }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .bottomLine(AppTheme.colors.line)
                .clickable(onClick = open)
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                    onClick {
                        open()
                        true
                    }
                }.heightIn(min = 78.dp)
                .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(range, fontWeight = FontWeight.SemiBold, color = AppTheme.colors.ink)
            Text(relative, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.muted)
        }
        Count(report.newMistakes, AppTheme.colors.danger)
        Count(report.solvedInReview, AppTheme.colors.success)
        Icon(AppIcons.Next, contentDescription = null, modifier = Modifier.size(20.dp), tint = AppTheme.colors.muted)
    }
}

@Composable
private fun Count(
    value: Int,
    color: Color,
) {
    Text(
        text = value.toString(),
        modifier = Modifier.widthIn(min = 58.dp),
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        color = color,
        textAlign = TextAlign.Center,
    )
}
