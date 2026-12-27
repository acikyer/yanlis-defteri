package com.yanlisdefteri.app.ui.home

import kotlinx.coroutines.flow.Flow

interface HomeSource {
    val summary: Flow<HomeSummary>

    suspend fun dismissCorruptDatabase(seenCopy: String)
}

data class HomeSummary(
    val savedCount: Int,
    val draftCount: Int,
    val processing: ProcessingProgress?,
    val dueToday: Int,
    val dailyGoal: Int,
    val doneToday: Int,
    val repeatedMistake: RepeatedMistake?,
    val corruptCopy: String? = null,
    val restoredAfterCorruption: Boolean = false,
)

data class ProcessingProgress(
    val done: Int,
    val total: Int,
)

data class RepeatedMistake(
    val topicId: String,
    val topicName: String,
    val count: Int,
)
