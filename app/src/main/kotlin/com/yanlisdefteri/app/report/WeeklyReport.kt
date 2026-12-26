package com.yanlisdefteri.app.report

import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.LocalDate

const val MAX_WEAK_TOPICS = 3

data class TopicCount(
    val id: String,
    val name: String,
    val count: Int,
)

data class WeekCounts(
    val newMistakes: Int,
    val solvedInReview: Int,
)

data class WeeklyReport(
    val weekStart: LocalDate,
    val newMistakes: Int,
    val solvedInReview: Int,
    val weakTopics: List<TopicCount>,
    /** Önceki hafta kayıt başlangıcından önceyse null. */
    val previous: WeekCounts?,
) {
    init {
        require(weekStart.dayOfWeek == DayOfWeek.MONDAY) { "Hafta pazartesi başlar: $weekStart" }
        require(weakTopics.size <= MAX_WEAK_TOPICS) { "En çok $MAX_WEAK_TOPICS zayıf konu verilir" }
    }

    val weekEnd: LocalDate get() = weekStart.plusDays(DayOfWeek.entries.size - 1L)
}

fun interface WeeklyReportSource {
    /** Tüm haftaların karnesi, yeniden eskiye. */
    fun reports(): Flow<List<WeeklyReport>>
}
