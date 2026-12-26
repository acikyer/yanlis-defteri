package com.yanlisdefteri.app.ui.topics

import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.curriculum.TopicRef
import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.review.TopicStatus
import com.yanlisdefteri.core.review.TopicStatuses

private class MeasuredTopic(
    val topic: MapTopic,
    val newestOpenIndex: Int,
)

// sortedWith kararlıdır: tam eşitlikte müfredat sırası korunur.
private val mostPendingFirst =
    compareByDescending<MeasuredTopic> { it.topic.pending }.thenBy { it.newestOpenIndex }

/** Konular müfredat sırasında, sıralama bütün derslerde çoktan aza döner. */
fun topicsContent(
    curriculum: Curriculum,
    entries: List<NotebookEntry>,
): TopicsUiState.Content {
    val measured = measuredTopics(curriculum, entries)
    val ranked = measured.filter { it.topic.pending > 0 }.sortedWith(mostPendingFirst)
    val weakest =
        ranked
            .filter { it.topic.level == TopicLevel.HIGH }
            .distinctBy { it.topic.ref.subject }
            .mapTo(HashSet()) { it.topic.ref.topic.id }

    fun marked(topic: MapTopic) = if (topic.ref.topic.id in weakest) topic.copy(level = TopicLevel.WEAKEST) else topic
    return TopicsUiState.Content(
        topics = measured.map { marked(it.topic) },
        ranking = ranked.map { marked(it.topic) },
        books = bookSummaries(entries),
        unassigned = unassignedPending(curriculum, entries),
    )
}

private fun measuredTopics(
    curriculum: Curriculum,
    entries: List<NotebookEntry>,
): List<MeasuredTopic> {
    val statuses = TopicStatuses.byTopic(entries)
    // Kayıtlar yeniden eskiye gelir; createdOn yalnız gün tuttuğu için aynı günü ayıramaz.
    val newestOpenIndexes =
        entries
            .withIndex()
            .filterNot { it.value.learned }
            .groupBy { it.value.topicId }
            .mapValues { (_, open) -> open.first().index }
    return curriculum.subjects.flatMap { own ->
        own.units.flatMap { unit ->
            unit.topics.map { topic ->
                val summary = statuses[topic.id]
                val level = levelOf(summary?.status ?: TopicStatus.NONE)
                val item = MapTopic(TopicRef(own.subject, unit, topic), summary?.openCount ?: 0, level)
                MeasuredTopic(item, newestOpenIndexes[topic.id] ?: Int.MAX_VALUE)
            }
        }
    }
}

private fun levelOf(status: TopicStatus): TopicLevel =
    when (status) {
        TopicStatus.NONE -> TopicLevel.NONE
        TopicStatus.OPEN_FEW -> TopicLevel.MEDIUM
        TopicStatus.OPEN_MANY -> TopicLevel.HIGH
        TopicStatus.LEARNED -> TopicLevel.DONE
    }

/** Anahtar yalnız konusu yazılmamış kaydı olan derste bulunur; değer bekleyen sayısıdır. */
private fun unassignedPending(
    curriculum: Curriculum,
    entries: List<NotebookEntry>,
): Map<Subject?, Int> =
    entries
        .filter { entry -> entry.topicId?.let(curriculum::topic) == null }
        .groupBy { it.subject }
        .mapValues { (_, own) -> own.count { !it.learned } }
