package com.yanlisdefteri.app.testing

import com.yanlisdefteri.app.report.TopicCount
import com.yanlisdefteri.app.report.WeekCounts
import com.yanlisdefteri.app.report.WeeklyReport
import java.time.LocalDate

val fixtureToday: LocalDate = LocalDate.of(2026, 12, 25)

val designTopics =
    listOf(
        TopicCount("m1", "Olasılık", 5),
        TopicCount("m2", "Cebirsel İfadeler", 4),
        TopicCount("m3", "Üslü İfadeler", 3),
    )

fun weeklyReport(
    weekStart: LocalDate = LocalDate.of(2026, 12, 21),
    newMistakes: Int = 14,
    solved: Int = 9,
    topics: List<TopicCount> = designTopics,
    previous: WeekCounts? = WeekCounts(18, 6),
) = WeeklyReport(weekStart, newMistakes, solved, topics, previous)

/** Tasarımdaki altı hafta, yeniden eskiye. */
val designReports: List<WeeklyReport> =
    listOf(14 to 9, 18 to 6, 16 to 8, 21 to 5, 19 to 4, 11 to 2).mapIndexed { index, (mistakes, solved) ->
        weeklyReport(LocalDate.of(2026, 12, 21).minusWeeks(index.toLong()), mistakes, solved)
    }
