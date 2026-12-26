package com.yanlisdefteri.core.review

import com.yanlisdefteri.core.model.NotebookEntry

enum class TopicStatus { NONE, OPEN_FEW, OPEN_MANY, LEARNED }

data class TopicSummary(
    val status: TopicStatus,
    val openCount: Int,
)

object TopicStatuses {
    private const val MANY = 3

    fun of(entries: List<NotebookEntry>): TopicSummary {
        val open = entries.count { !it.learned }
        val status =
            when {
                entries.isEmpty() -> TopicStatus.NONE
                open == 0 -> TopicStatus.LEARNED
                open < MANY -> TopicStatus.OPEN_FEW
                else -> TopicStatus.OPEN_MANY
            }
        return TopicSummary(status, open)
    }

    /** Kaydı olmayan konu haritada yer almaz; çağıran onu [TopicStatus.NONE] sayar. */
    fun byTopic(entries: List<NotebookEntry>): Map<String, TopicSummary> =
        entries
            .filter { it.topicId != null }
            .groupBy { it.topicId.orEmpty() }
            .mapValues { of(it.value) }
}
