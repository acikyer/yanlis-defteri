package com.yanlisdefteri.app.exam

import java.util.Locale
import kotlin.random.Random

const val DEFAULT_QUESTION_COUNT = 10
const val MINUTES_PER_QUESTION = 3
const val MIN_MINUTES = 1
const val MAX_MINUTES = 180
const val SECONDS_PER_MINUTE = 60

fun defaultQuestionCount(available: Int): Int = minOf(DEFAULT_QUESTION_COUNT, available)

fun defaultMinutes(questionCount: Int): Int =
    if (questionCount <= 0) 0 else (questionCount * MINUTES_PER_QUESTION).coerceIn(MIN_MINUTES, MAX_MINUTES)

/** Öğrenilmemişler önce; yetmezse öğrenilenlerden tamamlanır. */
fun pickQuestions(
    candidates: List<ExamQuestion>,
    count: Int,
    random: Random,
): List<ExamQuestion> {
    val (learned, pending) = candidates.partition { it.learned }
    return (pending.shuffled(random) + learned.shuffled(random)).take(count)
}

/** Dakika 60'ı geçse de saat hanesine dönmez: 90:00. */
fun formatCountdown(seconds: Long): String =
    String.format(Locale.ROOT, "%02d:%02d", seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE)
