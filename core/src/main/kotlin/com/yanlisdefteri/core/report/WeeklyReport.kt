package com.yanlisdefteri.core.report

import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.core.model.ReviewEvent
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class WeekStats(
    val newMistakes: Int,
    val solved: Int,
)

data class WeakTopic(
    val topicId: String,
    val count: Int,
)

data class WeeklyReport(
    val weekStart: LocalDate,
    val current: WeekStats,
    /** İlk haftada null. */
    val previous: WeekStats?,
    val weakestTopics: List<WeakTopic>,
    val headline: String,
) {
    val weekEnd: LocalDate get() = weekStart.plusWeeks(1).minusDays(1)
}

object WeeklyReports {
    private const val WEAKEST = 3

    fun weekStart(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun build(
        entries: List<NotebookEntry>,
        events: List<ReviewEvent>,
        anyDayInWeek: LocalDate,
    ): WeeklyReport {
        val start = weekStart(anyDayInWeek)
        val current = stats(entries, events, start)
        val firstActivity = (entries.map { it.createdOn } + events.map { it.date }).minOrNull()
        val hasEarlier = firstActivity != null && firstActivity.isBefore(start)
        val previous = if (hasEarlier) stats(entries, events, start.minusWeeks(1)) else null
        return WeeklyReport(
            weekStart = start,
            current = current,
            previous = previous,
            weakestTopics = weakest(entries, events, start),
            headline = headline(current, previous),
        )
    }

    fun headline(
        current: WeekStats,
        previous: WeekStats?,
    ): String {
        if (previous == null) return "İlk haftan: ${current.newMistakes} yanlış, ${current.solved} çözüm"
        val mistakes = current.newMistakes - previous.newMistakes
        val solved = current.solved - previous.solved
        val mistakePart = change(mistakes, "yanlış")
        val solvedPart = change(solved, "çözüm")
        return when {
            mistakePart != null && solvedPart != null -> "Geçen haftadan $mistakePart, $solvedPart"
            mistakePart != null -> "Geçen haftadan $mistakePart, çözüm sayısı aynı"
            solvedPart != null -> "Geçen haftadan $solvedPart, yanlış sayısı aynı"
            else -> "Geçen haftayla aynı: yanlış ve çözüm sayısı değişmedi"
        }
    }

    private fun change(
        delta: Int,
        noun: String,
    ): String? =
        when {
            delta > 0 -> "$delta $noun fazla"
            delta < 0 -> "${-delta} $noun az"
            else -> null
        }

    private fun inWeek(
        date: LocalDate,
        start: LocalDate,
    ): Boolean = !date.isBefore(start) && date.isBefore(start.plusWeeks(1))

    private fun stats(
        entries: List<NotebookEntry>,
        events: List<ReviewEvent>,
        start: LocalDate,
    ) = WeekStats(
        newMistakes = entries.count { inWeek(it.createdOn, start) },
        solved = events.filter { it.solved && inWeek(it.date, start) }.distinctBy { it.entryId }.size,
    )

    private fun weakest(
        entries: List<NotebookEntry>,
        events: List<ReviewEvent>,
        start: LocalDate,
    ): List<WeakTopic> {
        val topicOf = entries.associate { it.id to it.topicId }
        val added = entries.filter { inWeek(it.createdOn, start) }.mapNotNull { it.topicId }
        val failed = events.filter { !it.solved && inWeek(it.date, start) }.mapNotNull { topicOf[it.entryId] }
        return (added + failed)
            .groupingBy { it }
            .eachCount()
            .map { WeakTopic(it.key, it.value) }
            .sortedWith(compareByDescending<WeakTopic> { it.count }.thenBy { it.topicId })
            .take(WEAKEST)
    }
}
