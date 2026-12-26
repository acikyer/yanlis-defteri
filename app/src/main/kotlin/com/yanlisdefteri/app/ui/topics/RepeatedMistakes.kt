package com.yanlisdefteri.app.ui.topics

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private const val REPEAT_THRESHOLD = 3

/** Öğrenilenler de sayılır: ölçülen, bu ay konuda kaç kez yanlış yapıldığıdır. */
fun repeatedMistake(
    topics: List<TopicInfo>,
    records: List<MistakeRecord>,
    today: LocalDate,
    zone: ZoneId,
): RepeatedMistake? {
    val month = YearMonth.from(today)
    val byTopic =
        records
            .filter { YearMonth.from(it.savedAt.atZone(zone)) == month }
            .groupBy { it.topicId }
    return topics
        .mapNotNull { topic -> byTopic[topic.id]?.let { topic to it } }
        .filter { (_, own) -> own.size >= REPEAT_THRESHOLD }
        .sortedWith(
            compareByDescending<Pair<TopicInfo, List<MistakeRecord>>> { it.second.size }
                .thenByDescending { pair -> pair.second.maxOf { it.savedAt } },
        ).firstOrNull()
        ?.let { (topic, own) -> RepeatedMistake(topic.id, topic.name, own.size) }
}
