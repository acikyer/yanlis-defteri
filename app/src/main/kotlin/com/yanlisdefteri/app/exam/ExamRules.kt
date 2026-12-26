package com.yanlisdefteri.app.exam

import com.yanlisdefteri.data.db.ExamEntity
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

fun ExamSource.remainingSeconds(exam: ExamEntity): Long = secondsRoundedUp(exams.remainingMillis(exam))

/** Son saniye bitmeden 00:00 görünmez. */
fun secondsRoundedUp(millis: Long): Long = (millis + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND

/** Dakika 60'ı geçse de saat hanesine dönmez: 90:00. */
fun formatCountdown(seconds: Long): String =
    String.format(Locale.ROOT, "%02d:%02d", seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE)
