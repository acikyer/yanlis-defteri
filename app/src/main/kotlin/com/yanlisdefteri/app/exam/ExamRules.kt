package com.yanlisdefteri.app.exam

import com.yanlisdefteri.data.db.ExamEntity
import java.time.Clock
import java.util.Locale

const val DEFAULT_QUESTION_COUNT = 10
const val MINUTES_PER_QUESTION = 3
const val MIN_MINUTES = 1
const val MAX_MINUTES = 180
const val SECONDS_PER_MINUTE = 60
private const val MILLIS_PER_SECOND = 1000L

fun defaultQuestionCount(available: Int): Int = minOf(DEFAULT_QUESTION_COUNT, available)

fun defaultMinutes(questionCount: Int): Int =
    if (questionCount <= 0) 0 else (questionCount * MINUTES_PER_QUESTION).coerceIn(MIN_MINUTES, MAX_MINUTES)

/** Saat geri alınırsa kalan süre toplam süreyi aşmaz. */
fun remainingSeconds(
    exam: ExamEntity,
    clock: Clock,
): Long {
    val left = (exam.endsAt - clock.millis()).coerceIn(0, exam.durationSeconds * MILLIS_PER_SECOND)
    return (left + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND
}

/** Dakika 60'ı geçse de saat hanesine dönmez: 90:00. */
fun formatCountdown(seconds: Long): String =
    String.format(Locale.ROOT, "%02d:%02d", seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE)
