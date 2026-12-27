package com.yanlisdefteri.app.ui.home

import com.yanlisdefteri.app.ui.todayFlow
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.core.review.DailyGoal
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.data.db.BatchProgress
import com.yanlisdefteri.data.db.QuestionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.LocalDate
import com.yanlisdefteri.core.review.RepeatedMistake as RepeatRule

class DataHomeSource(
    private val data: DataContainer,
    private val curriculum: Flow<Curriculum>,
    clock: Clock,
) : HomeSource {
    private val dismissals = MutableStateFlow(0)

    override suspend fun dismissCorruptDatabase() {
        data.dismissCorruptDatabase()
        dismissals.update { it + 1 }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override val summary: Flow<HomeSummary> = todayFlow(clock).flatMapLatest(::summaryOn)

    private fun summaryOn(today: LocalDate): Flow<HomeSummary> {
        val notebook = data.questions.observeEntries().combine(curriculum) { entries, topics -> entries to topics }
        val pending =
            data.questions
                .observeByStatus(QuestionStatus.DRAFT)
                .combine(data.photoQueue.observeCurrent()) { drafts, batch -> drafts.size to progress(batch) }
        val review =
            combine(
                data.reviews.observeDue(today),
                data.reviews.observeDoneCount(today),
                // Ayar okuma Keystore'da anahtar çözer.
                data.settings.settings
                    .map { it.preferences.dailyGoal }
                    .distinctUntilChanged()
                    .flowOn(Dispatchers.IO),
            ) { due, done, goal -> Triple(DailyGoal.remainingToday(due.size, goal, done), goal, done) }
        val corrupt = dismissals.map { data.corruptDatabaseCopy() != null }
        return combine(notebook, pending, review, corrupt) { (entries, topics), (drafts, processing), (due, goal, done), broken ->
            HomeSummary(
                savedCount = entries.size,
                draftCount = drafts,
                processing = processing,
                dueToday = due,
                dailyGoal = goal,
                doneToday = done,
                repeatedMistake = repeated(entries, topics, today),
                databaseCorrupt = broken,
            )
        }.distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }

    private fun progress(batch: BatchProgress?): ProcessingProgress? =
        batch?.takeIf { it.finishedAt == null }?.let { ProcessingProgress(it.finished, it.total) }

    private fun repeated(
        entries: List<NotebookEntry>,
        topics: Curriculum,
        today: LocalDate,
    ): RepeatedMistake? {
        val listed = entries.filter { entry -> entry.topicId?.let { topics.topic(it) } != null }
        return RepeatRule.warning(listed, today)?.let { warning ->
            topics.topic(warning.topicId)?.let { RepeatedMistake(warning.topicId, it.topic.name, warning.count) }
        }
    }
}
