package com.yanlisdefteri.app.report

import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.core.model.ReviewEvent
import com.yanlisdefteri.core.report.WeeklyReports
import com.yanlisdefteri.data.question.QuestionRepository
import com.yanlisdefteri.data.review.ReviewRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import java.time.LocalDate
import com.yanlisdefteri.core.report.WeeklyReport as CoreReport

class DataWeeklyReportSource(
    private val questions: QuestionRepository,
    private val reviews: ReviewRepository,
    private val curriculum: Flow<Curriculum>,
    private val days: Flow<LocalDate>,
    private val unknownTopic: String,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : WeeklyReportSource {
    override fun reports(): Flow<List<WeeklyReport>> =
        combine(questions.observeEntries(), reviews.observeEvents(), curriculum, days, ::history).flowOn(dispatcher)

    private fun history(
        entries: List<NotebookEntry>,
        events: List<ReviewEvent>,
        curriculum: Curriculum,
        today: LocalDate,
    ): List<WeeklyReport> {
        val activity = entries.map { it.createdOn } + events.map { it.date }
        if (activity.isEmpty()) return emptyList()
        val thisWeek = WeeklyReports.weekStart(today)
        // Saat ileriyken kaydedilen haftalar henüz yaşanmadı sayılır.
        val earlier = activity.map(WeeklyReports::weekStart).filter { it < thisWeek }.distinct()
        return (earlier + thisWeek)
            .sortedDescending()
            .map { WeeklyReports.build(entries, events, it).named(curriculum) }
    }

    private fun CoreReport.named(curriculum: Curriculum) =
        WeeklyReport(
            weekStart = weekStart,
            newMistakes = current.newMistakes,
            solvedInReview = current.solved,
            weakTopics =
                weakestTopics.map {
                    TopicCount(it.topicId, curriculum.topic(it.topicId)?.topic?.name ?: unknownTopic, it.count)
                },
            previous = previous?.let { WeekCounts(it.newMistakes, it.solved) },
        )
}
