package com.yanlisdefteri.app.ui.notebook

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.yanlisdefteri.app.R
import com.yanlisdefteri.core.model.Subject
import java.time.LocalDate

@Composable
fun dateFilterLabel(
    date: DateFilter,
    today: LocalDate,
): String =
    when (date) {
        DateFilter.All -> stringResource(R.string.filter_any)
        DateFilter.ThisWeek -> stringResource(R.string.filter_this_week)
        DateFilter.ThisMonth -> stringResource(R.string.filter_this_month)
        is DateFilter.Range -> stringResource(R.string.filter_range, formatDay(date.start, today), formatDay(date.end, today))
    }

@Composable
fun filterSummary(
    filter: NotebookFilter,
    all: List<NotebookQuestion>,
    today: LocalDate,
    topics: Map<Subject, List<NotebookTopic>>,
): String {
    val topicNames = topicOptions(all, null, topics, filter.topicIds).filter { it.id in filter.topicIds }.map { it.name }
    val date = if (filter.date == DateFilter.All) null else dateFilterLabel(filter.date, today)
    val reasons = filter.reasons.sorted().map { stringResource(it.labelRes) }
    return (
        listOfNotNull(filter.subject?.shortName) + topicNames + listOfNotNull(filter.bookName, filter.testName, date) +
            reasons
    ).joinToString(" · ")
}
