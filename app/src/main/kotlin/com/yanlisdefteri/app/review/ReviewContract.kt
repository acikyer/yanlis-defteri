package com.yanlisdefteri.app.review

import kotlinx.coroutines.flow.Flow
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

data class ReviewCard(
    val questionId: String,
    val topicName: String,
    val image: File,
    val solutionImage: File?,
    val solutionAddedOn: LocalDate?,
    val lastResult: LastResult?,
)

data class LastResult(
    val solved: Boolean,
    val date: LocalDate,
)

data class ReviewProgress(
    val dueCount: Int,
    val doneToday: Int,
)

data class ReviewSettings(
    val dailyGoal: Int,
    val reminderEnabled: Boolean,
    val reminderTime: LocalTime,
)

interface ReviewGateway {
    /** En çok gecikmiş soru önce gelir. */
    suspend fun dueCards(today: LocalDate): List<ReviewCard>

    /** Silinmiş sorular sonuçta yer almaz. */
    suspend fun cards(ids: List<String>): List<ReviewCard>

    /** Soru artık yoksa hiçbir şey yazmaz ve false döner. */
    suspend fun recordResult(
        questionId: String,
        solved: Boolean,
        today: LocalDate,
    ): Boolean

    fun progress(today: LocalDate): Flow<ReviewProgress>
}

interface ReviewSettingsGateway {
    val settings: Flow<ReviewSettings>

    suspend fun save(settings: ReviewSettings)
}
