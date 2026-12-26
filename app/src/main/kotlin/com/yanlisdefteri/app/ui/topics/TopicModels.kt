package com.yanlisdefteri.app.ui.topics

import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.flow.Flow
import java.time.Instant

data class TopicInfo(
    val id: String,
    val subject: Subject,
    val name: String,
)

data class MistakeRecord(
    val topicId: String?,
    val subject: Subject?,
    val bookName: String?,
    val testName: String?,
    val savedAt: Instant,
    val learned: Boolean,
)

interface MistakeSource {
    /** Müfredat sırasındadır; eşitlikler bu sıraya göre çözülür. */
    val topics: List<TopicInfo>
    val records: Flow<List<MistakeRecord>>
}

enum class TopicLevel { WEAKEST, HIGH, MEDIUM, DONE, NONE }

data class TopicSummary(
    val topic: TopicInfo,
    val pending: Int,
    val level: TopicLevel,
)

data class TestCount(
    val name: String,
    val count: Int,
)

data class BookSummary(
    val name: String,
    val total: Int,
    val subjects: List<Subject>,
    val tests: List<TestCount>,
    val withoutTest: Int,
)

data class RepeatedMistake(
    val topicId: String,
    val topicName: String,
    val count: Int,
)
