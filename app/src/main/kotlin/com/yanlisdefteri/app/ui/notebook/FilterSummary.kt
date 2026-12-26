package com.yanlisdefteri.app.ui.notebook

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.yanlisdefteri.app.R
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.notebook.DateFilter
import com.yanlisdefteri.core.notebook.EntryFilter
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
        is DateFilter.Custom -> customLabel(date, today)
    }

/** Seçici her zaman iki ucu da verir. */
@Composable
private fun customLabel(
    date: DateFilter.Custom,
    today: LocalDate,
): String {
    val from = date.from?.let { formatDay(it, today) }.orEmpty()
    val to = date.to?.let { formatDay(it, today) }.orEmpty()
    return stringResource(R.string.filter_range, from, to)
}

@Composable
fun filterSummary(
    filter: EntryFilter,
    all: List<NotebookQuestion>,
    today: LocalDate,
    curriculum: Curriculum,
): String {
    val topicNames = topicOptions(all, null, curriculum, filter.topicIds).filter { it.id in filter.topicIds }.map { it.name }
    val date = if (filter.date == DateFilter.All) null else dateFilterLabel(filter.date, today)
    val reasons = filter.reasons.sorted().map { it.displayName }
    return (
        listOfNotNull(filter.subject?.shortName) + topicNames + listOfNotNull(filter.book, filter.test, date) +
            reasons
    ).joinToString(" · ")
}
