package com.yanlisdefteri.app.ui.topics

import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Test

private val topics =
    listOf(
        TopicInfo("a", Subject.MATH, "A"),
        TopicInfo("b", Subject.MATH, "B"),
        TopicInfo("c", Subject.SCIENCE, "C"),
    )

class TopicStatsTest {
    private fun levels(records: List<MistakeRecord>) = topicSummaries(topics, records).map { it.level }

    @Test
    fun noRecordsMeansNoneInCurriculumOrder() {
        val summaries = topicSummaries(topics, emptyList())

        assertEquals(listOf("a", "b", "c"), summaries.map { it.topic.id })
        assertEquals(List(3) { TopicLevel.NONE }, summaries.map { it.level })
        assertEquals(emptyList<TopicSummary>(), rankedTopics(topics, emptyList()))
    }

    @Test
    fun emptyTopicListGivesEmptyResults() {
        assertEquals(emptyList<TopicSummary>(), topicSummaries(emptyList(), records(3, "a")))
    }

    @Test
    fun twoPendingIsMediumAndThreeIsWeakest() {
        assertEquals(TopicLevel.MEDIUM, levels(records(1, "a"))[0])
        assertEquals(TopicLevel.MEDIUM, levels(records(2, "a"))[0])
        assertEquals(TopicLevel.WEAKEST, levels(records(3, "a"))[0])
    }

    @Test
    fun onlyOneWeakestPerSubject() {
        val result = levels(records(4, "a") + records(3, "b") + records(3, "c", Subject.SCIENCE))

        assertEquals(listOf(TopicLevel.WEAKEST, TopicLevel.HIGH, TopicLevel.WEAKEST), result)
    }

    @Test
    fun allLearnedIsDoneAndLearnedDoesNotCountAsPending() {
        val records = List(4) { record("a", learned = true) } + record("b", learned = true) + record("b")

        val summaries = topicSummaries(topics, records)

        assertEquals(listOf(0, 1, 0), summaries.map { it.pending })
        assertEquals(listOf(TopicLevel.DONE, TopicLevel.MEDIUM, TopicLevel.NONE), summaries.map { it.level })
    }

    @Test
    fun tieGoesToMostRecentPendingThenCurriculumOrder() {
        val older = List(3) { record("a", savedAt = "2026-12-01T00:00:00Z") }
        val newer = List(3) { record("b", savedAt = "2026-12-02T00:00:00Z") }
        // Öğrenilen yeni kayıt eşitliği etkilemez.
        val learned = record("a", savedAt = "2026-12-20T00:00:00Z", learned = true)

        assertEquals(TopicLevel.WEAKEST, levels(older + newer + learned)[1])
        assertEquals(listOf("b", "a"), rankedTopics(topics, older + newer + learned).map { it.topic.id })
        assertEquals(TopicLevel.WEAKEST, levels(records(3, "b") + records(3, "a"))[0])
        assertEquals(listOf("a", "b"), rankedTopics(topics, records(3, "b") + records(3, "a")).map { it.topic.id })
    }

    @Test
    fun unknownAndMissingTopicsAreIgnored() {
        val records = records(5, "yok") + List(5) { record(topicId = null) } + record("b")

        assertEquals(listOf(0, 1, 0), topicSummaries(topics, records).map { it.pending })
        assertEquals(listOf("b"), rankedTopics(topics, records).map { it.topic.id })
    }

    @Test
    fun rankingCoversAllSubjectsMostFirst() {
        val ranking = rankedTopics(topics, records(1, "a") + records(5, "c", Subject.SCIENCE) + records(2, "b"))

        assertEquals(listOf("c" to 5, "b" to 2, "a" to 1), ranking.map { it.topic.id to it.pending })
    }

    @Test
    fun pendingWithoutKnownTopicIsCountedPerSubject() {
        val records =
            records(2, "yok") + record(topicId = null) + record(topicId = null, subject = null) +
                record(topicId = null, subject = Subject.SCIENCE, learned = true) + record("b")

        val unassigned = unassignedPending(topics, records)

        assertEquals(mapOf(Subject.MATH to 3, null to 1, Subject.SCIENCE to 0), unassigned)
        assertEquals(emptyMap<Subject?, Int>(), unassignedPending(topics, records(3, "a")))
    }
}
