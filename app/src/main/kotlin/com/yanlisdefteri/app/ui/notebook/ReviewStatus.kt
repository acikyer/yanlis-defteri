package com.yanlisdefteri.app.ui.notebook

import com.yanlisdefteri.core.text.TurkishText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

sealed interface ReviewStatus {
    data object Learned : ReviewStatus

    data object Today : ReviewStatus

    data object Tomorrow : ReviewStatus

    data class InDays(
        val days: Int,
    ) : ReviewStatus
}

fun reviewStatus(
    question: NotebookQuestion,
    today: LocalDate,
): ReviewStatus? {
    val days = question.nextReviewOn?.let { ChronoUnit.DAYS.between(today, it).toInt() }
    return when {
        question.learned -> ReviewStatus.Learned
        days == null -> null
        days <= 0 -> ReviewStatus.Today
        days == 1 -> ReviewStatus.Tomorrow
        else -> ReviewStatus.InDays(days)
    }
}

private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", TurkishText.locale)
private val dayMonthYear = DateTimeFormatter.ofPattern("d MMMM yyyy", TurkishText.locale)

/** Yıl yalnız bu yıldan farklıysa yazılır. */
fun formatDay(
    day: LocalDate,
    today: LocalDate,
): String = day.format(if (day.year == today.year) dayMonth else dayMonthYear)
