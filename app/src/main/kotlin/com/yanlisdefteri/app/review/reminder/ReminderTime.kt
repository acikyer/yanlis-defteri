package com.yanlisdefteri.app.review.reminder

import com.yanlisdefteri.app.review.ReviewProgress
import java.time.LocalTime
import java.time.ZonedDateTime

/** Şu andan kesin olarak sonraki ilk seçili saat; yaz saati boşluğuna düşen saat ileri kayar. */
fun nextReminderAt(
    now: ZonedDateTime,
    time: LocalTime,
): ZonedDateTime {
    val today = ZonedDateTime.of(now.toLocalDate(), time, now.zone)
    return if (today.isAfter(now)) today else ZonedDateTime.of(now.toLocalDate().plusDays(1), time, now.zone)
}

fun reminderCount(
    progress: ReviewProgress,
    dailyGoal: Int,
): Int = minOf(progress.dueCount, dailyGoal - progress.doneToday).coerceAtLeast(0)
