package com.yanlisdefteri.app.review.reminder

import com.yanlisdefteri.app.review.ReviewProgress
import com.yanlisdefteri.core.review.DailyGoal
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

/** Geç ya da kaymış koşu bugünün saati gelmeden bildirim atmasın. */
fun reminderTimeReached(
    now: ZonedDateTime,
    time: LocalTime,
): Boolean = !now.isBefore(ZonedDateTime.of(now.toLocalDate(), time, now.zone))

fun reminderCount(
    progress: ReviewProgress,
    dailyGoal: Int,
): Int = DailyGoal.remainingToday(progress.dueCount, dailyGoal, progress.doneToday)
