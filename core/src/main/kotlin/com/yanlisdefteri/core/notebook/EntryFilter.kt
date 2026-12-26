package com.yanlisdefteri.core.notebook

import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.report.WeeklyReports
import com.yanlisdefteri.core.text.TurkishText
import java.time.LocalDate
import java.time.YearMonth

sealed interface DateFilter {
    data object All : DateFilter

    data object ThisWeek : DateFilter

    data object ThisMonth : DateFilter

    /** Uçlar dahildir; boş uç sınırsız sayılır. */
    data class Custom(
        val from: LocalDate?,
        val to: LocalDate?,
    ) : DateFilter
}

/** Boş küme ya da null alan "süzme yok" demektir. */
data class EntryFilter(
    val subject: Subject? = null,
    val topicIds: Set<String> = emptySet(),
    val book: String? = null,
    val test: String? = null,
    val date: DateFilter = DateFilter.All,
    val reasons: Set<MistakeReason> = emptySet(),
) {
    fun apply(
        entries: List<NotebookEntry>,
        today: LocalDate,
    ): List<NotebookEntry> = entries.filter { matches(it, today) }

    private fun matches(
        entry: NotebookEntry,
        today: LocalDate,
    ): Boolean =
        (subject == null || entry.subject == subject) &&
            (topicIds.isEmpty() || entry.topicId in topicIds) &&
            sameName(book, entry.book) &&
            sameName(test, entry.test) &&
            (reasons.isEmpty() || entry.mistakeReason in reasons) &&
            inRange(entry.createdOn, today)

    private fun sameName(
        wanted: String?,
        actual: String,
    ): Boolean = wanted == null || TurkishText.matchKey(wanted) == TurkishText.matchKey(actual)

    private fun inRange(
        day: LocalDate,
        today: LocalDate,
    ): Boolean =
        when (date) {
            DateFilter.All -> {
                true
            }

            DateFilter.ThisWeek -> {
                WeeklyReports.weekStart(day) == WeeklyReports.weekStart(today)
            }

            DateFilter.ThisMonth -> {
                YearMonth.from(day) == YearMonth.from(today)
            }

            is DateFilter.Custom -> {
                (date.from == null || !day.isBefore(date.from)) && (date.to == null || !day.isAfter(date.to))
            }
        }
}
