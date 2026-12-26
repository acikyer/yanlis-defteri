package com.yanlisdefteri.app.ui.topics

import com.yanlisdefteri.core.model.Subject
import java.time.Instant

private const val HIGH_PENDING = 3

private class PendingTopic(
    val topic: TopicInfo,
    val pending: List<MistakeRecord>,
    val recorded: Boolean,
) {
    val newest: Instant = pending.maxOfOrNull { it.savedAt } ?: Instant.MIN
}

// sortedWith kararlıdır: tam eşitlikte müfredat sırası korunur.
private val mostPendingFirst =
    compareByDescending<PendingTopic> { it.pending.size }.thenByDescending { it.newest }

/** Konular verildikleri (müfredat) sırayla döner. */
fun topicSummaries(
    topics: List<TopicInfo>,
    records: List<MistakeRecord>,
): List<TopicSummary> {
    val grouped = pendingTopics(topics, records)
    val weakest =
        grouped
            .filter { it.pending.size >= HIGH_PENDING }
            .sortedWith(mostPendingFirst)
            .distinctBy { it.topic.subject }
            .mapTo(HashSet()) { it.topic.id }
    return grouped.map { TopicSummary(it.topic, it.pending.size, levelOf(it, it.topic.id in weakest)) }
}

/** Bekleyeni olan konular, bütün derslerde çoktan aza. */
fun rankedTopics(
    topics: List<TopicInfo>,
    records: List<MistakeRecord>,
): List<TopicSummary> {
    val summaries = topicSummaries(topics, records).associateBy { it.topic.id }
    return pendingTopics(topics, records)
        .filter { it.pending.isNotEmpty() }
        .sortedWith(mostPendingFirst)
        .mapNotNull { summaries[it.topic.id] }
}

/** Anahtar yalnız konusu yazılmamış kaydı olan derste bulunur; değer bekleyen sayısıdır. */
fun unassignedPending(
    topics: List<TopicInfo>,
    records: List<MistakeRecord>,
): Map<Subject?, Int> {
    val known = topics.mapTo(HashSet()) { it.id }
    return records
        .filterNot { it.topicId in known }
        .groupBy { it.subject }
        .mapValues { (_, own) -> own.count { !it.learned } }
}

private fun pendingTopics(
    topics: List<TopicInfo>,
    records: List<MistakeRecord>,
): List<PendingTopic> {
    val byTopic = records.groupBy { it.topicId }
    return topics.map { topic ->
        val own = byTopic[topic.id].orEmpty()
        PendingTopic(topic, own.filterNot { it.learned }, own.isNotEmpty())
    }
}

private fun levelOf(
    topic: PendingTopic,
    weakest: Boolean,
): TopicLevel =
    when {
        weakest -> TopicLevel.WEAKEST
        topic.pending.size >= HIGH_PENDING -> TopicLevel.HIGH
        topic.pending.isNotEmpty() -> TopicLevel.MEDIUM
        topic.recorded -> TopicLevel.DONE
        else -> TopicLevel.NONE
    }
