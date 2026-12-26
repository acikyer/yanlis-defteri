package com.yanlisdefteri.app.ui.notebook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.Chip
import com.yanlisdefteri.app.ui.components.ChipGrid
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.components.ValueRow
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.notebook.DateFilter
import com.yanlisdefteri.core.notebook.EntryFilter
import java.time.LocalDate

private const val LARGE_FONT = 1.2f

private enum class FilterSheet { NONE, TOPIC, BOOK, TEST, DATE }

/** `filter` taslaktır; yalnız `onApply` ile deftere geçer. */
@Composable
fun FilterScreen(
    filter: EntryFilter,
    questions: List<NotebookQuestion>,
    today: LocalDate,
    onFilterChange: (EntryFilter) -> Unit,
    onApply: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    curriculum: Curriculum = Curriculum(1, emptyList()),
) {
    var sheet by rememberSaveable { mutableStateOf(FilterSheet.NONE) }
    Column(modifier.fillMaxSize()) {
        TopHeader(title = stringResource(R.string.filter_title), onBack = onBack) {
            TextButton(onClick = { onFilterChange(EntryFilter()) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.filter_clear), style = AppTheme.typography.titleSmall)
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            SubjectSection(filter.subject) { onFilterChange(filter.withSubject(it, questions, curriculum)) }
            TopicBookTestRows(filter, questions, curriculum) { sheet = it }
            DateSection(filter.date, today, onFilterChange = { onFilterChange(filter.copy(date = it)) }) {
                sheet = FilterSheet.DATE
            }
            ReasonSection(filter.reasons) { reason ->
                val reasons = if (reason in filter.reasons) filter.reasons - reason else filter.reasons + reason
                onFilterChange(filter.copy(reasons = reasons))
            }
        }
        val count = filter.matching(questions, today).size
        BottomActionBar {
            AppButton(
                text = if (count == 0) stringResource(R.string.filter_show_none) else stringResource(R.string.filter_show, count),
                onClick = onApply,
                modifier = Modifier.fillMaxWidth(),
                enabled = count > 0,
            )
        }
    }
    val close = { sheet = FilterSheet.NONE }
    when (sheet) {
        FilterSheet.NONE -> Unit
        FilterSheet.TOPIC -> TopicSheet(filter, questions, curriculum, onFilterChange, close)
        FilterSheet.BOOK -> BookSheet(filter, questions, onFilterChange, close)
        FilterSheet.TEST -> TestSheet(filter, questions, onFilterChange, close)
        FilterSheet.DATE -> DateRangeDialog(filter.date, { onFilterChange(filter.copy(date = it)) }, close)
    }
}

/** Büyük yazıda üç sütun kelimeleri böler. */
@Composable
fun SubjectSection(
    selected: Subject?,
    onSelect: (Subject?) -> Unit,
) {
    SectionTitle(stringResource(R.string.filter_subject))
    ChipGrid(
        options = Subject.entries,
        label = { it.shortName },
        isSelected = { it == selected },
        onClick = { onSelect(if (it == selected) null else it) },
        columns = if (LocalDensity.current.fontScale > LARGE_FONT) 2 else 3,
    )
}

@Composable
private fun TopicBookTestRows(
    filter: EntryFilter,
    questions: List<NotebookQuestion>,
    curriculum: Curriculum,
    onOpen: (FilterSheet) -> Unit,
) {
    val any = stringResource(R.string.filter_any)
    val topics =
        topicOptions(questions, null, curriculum, filter.topicIds).filter { it.id in filter.topicIds }.joinToString { it.name }
    Column(Modifier.padding(top = 10.dp)) {
        ValueRow(stringResource(R.string.filter_topic), topics.ifEmpty { any }, { onOpen(FilterSheet.TOPIC) })
        ValueRow(stringResource(R.string.filter_book), filter.book ?: any, { onOpen(FilterSheet.BOOK) })
        ValueRow(stringResource(R.string.filter_test), filter.test ?: any, { onOpen(FilterSheet.TEST) })
    }
}

@Composable
private fun DateSection(
    date: DateFilter,
    today: LocalDate,
    onFilterChange: (DateFilter) -> Unit,
    onPick: () -> Unit,
) {
    SectionTitle(stringResource(R.string.filter_date))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(DateFilter.ThisWeek, DateFilter.ThisMonth, DateFilter.All).forEach { option ->
            Chip(dateFilterLabel(option, today), date == option, { onFilterChange(option) })
        }
        Chip(stringResource(R.string.filter_pick_date), date is DateFilter.Custom, onPick)
    }
    if (date is DateFilter.Custom) {
        Text(dateFilterLabel(date, today), style = AppTheme.typography.bodyMedium, color = AppTheme.colors.muted)
    }
}

@Composable
private fun ReasonSection(
    selected: Set<MistakeReason>,
    onToggle: (MistakeReason) -> Unit,
) {
    SectionTitle(stringResource(R.string.filter_reason))
    ReasonChips(isSelected = { it in selected }, onClick = onToggle)
}

@Composable
fun ReasonChips(
    isSelected: (MistakeReason) -> Boolean,
    onClick: (MistakeReason) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MistakeReason.entries.forEach { reason ->
            Chip(reason.displayName, isSelected(reason), { onClick(reason) })
        }
    }
}
