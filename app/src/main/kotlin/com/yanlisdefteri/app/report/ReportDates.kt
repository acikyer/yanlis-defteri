package com.yanlisdefteri.app.report

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val turkish = Locale.forLanguageTag("tr-TR")
private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", turkish)
private val dayMonthYear = DateTimeFormatter.ofPattern("d MMMM yyyy", turkish)

fun mondayOf(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

/** 0 bu hafta, 1 geçen hafta; ileri tarihli kayıt bu hafta sayılır. */
fun weeksAgo(
    weekStart: LocalDate,
    today: LocalDate,
): Int =
    ChronoUnit.WEEKS
        .between(weekStart, mondayOf(today))
        .toInt()
        .coerceAtLeast(0)

/** "21–27 Aralık 2026"; ay ya da yıl değişiyorsa iki uçta da yazılır. */
fun weekRange(
    start: LocalDate,
    end: LocalDate,
    withYear: Boolean = true,
): String {
    val last = if (withYear) dayMonthYear else dayMonth
    val first =
        when {
            start.year != end.year -> start.format(dayMonthYear)
            start.month != end.month -> start.format(dayMonth)
            else -> start.dayOfMonth.toString()
        }
    val lastText = end.format(if (start.year != end.year) dayMonthYear else last)
    return "$first–$lastText"
}
