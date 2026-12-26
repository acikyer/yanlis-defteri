package com.yanlisdefteri.app.ui.topics

import com.yanlisdefteri.core.curriculum.TopicRef
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.report.TestCount

enum class TopicLevel { WEAKEST, HIGH, MEDIUM, DONE, NONE }

data class MapTopic(
    val ref: TopicRef,
    val pending: Int,
    val level: TopicLevel,
)

data class BookSummary(
    val name: String,
    val total: Int,
    val subjects: List<Subject>,
    val tests: List<TestCount>,
    val withoutTest: Int,
)
