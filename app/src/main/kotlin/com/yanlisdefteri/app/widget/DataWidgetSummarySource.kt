package com.yanlisdefteri.app.widget

import com.yanlisdefteri.core.review.DailyGoal
import com.yanlisdefteri.data.question.QuestionRepository
import com.yanlisdefteri.data.review.ReviewRepository
import com.yanlisdefteri.data.settings.SettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class DataWidgetSummarySource(
    private val questions: QuestionRepository,
    private val reviews: ReviewRepository,
    private val settings: SettingsRepository,
) : WidgetSummarySource {
    override suspend fun summary(today: LocalDate): WidgetSummary = observe(today).first()

    /** Widget'ta görünen sayıların her değişimi. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun changes(days: Flow<LocalDate>): Flow<WidgetSummary> = days.flatMapLatest(::observe).distinctUntilChanged()

    private fun observe(today: LocalDate): Flow<WidgetSummary> =
        combine(
            reviews.observeDue(today),
            reviews.observeDoneCount(today),
            settings.settings.map { it.preferences.dailyGoal },
            questions.observeEntries().map { it.isEmpty() },
        ) { due, done, goal, empty ->
            WidgetSummary(
                dueCount = DailyGoal.remainingToday(due.size, goal, done),
                dailyGoal = goal,
                doneToday = done,
                notebookEmpty = empty,
            )
        }
}
