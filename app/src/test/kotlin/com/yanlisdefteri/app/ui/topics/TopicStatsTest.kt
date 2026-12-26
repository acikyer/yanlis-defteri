package com.yanlisdefteri.app.ui.topics

import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.curriculum.CurriculumUnit
import com.yanlisdefteri.core.curriculum.SubjectCurriculum
import com.yanlisdefteri.core.curriculum.Topic
import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Test

private fun subject(
    subject: Subject,
    vararg ids: String,
) = SubjectCurriculum(subject, listOf(CurriculumUnit("u$subject", "Ünite", ids.map { Topic(it, it) })))

private val small = Curriculum(1, listOf(subject(Subject.MATH, "a", "b"), subject(Subject.SCIENCE, "c")))

class TopicStatsTest {
    private fun content(entries: List<NotebookEntry>) = topicsContent(small, entries)

    private fun levels(entries: List<NotebookEntry>) = content(entries).topics.map { it.level }

    private fun rankedIds(entries: List<NotebookEntry>) = content(entries).ranking.map { it.ref.topic.id }

    @Test
    fun noRecordsMeansNoneInCurriculumOrder() {
        val content = content(emptyList())

        assertEquals(listOf("a", "b", "c"), content.topics.map { it.ref.topic.id })
        assertEquals(List(3) { TopicLevel.NONE }, content.topics.map { it.level })
        assertEquals(emptyList<MapTopic>(), content.ranking)
    }

    @Test
    fun twoPendingIsMediumAndThreeIsWeakest() {
        assertEquals(TopicLevel.MEDIUM, levels(entries(1, "a"))[0])
        assertEquals(TopicLevel.MEDIUM, levels(entries(2, "a"))[0])
        assertEquals(TopicLevel.WEAKEST, levels(entries(3, "a"))[0])
    }

    @Test
    fun onlyOneWeakestPerSubject() {
        val records = entries(4, "a") + entries(3, "b") + entries(3, "c", Subject.SCIENCE)

        assertEquals(listOf(TopicLevel.WEAKEST, TopicLevel.HIGH, TopicLevel.WEAKEST), levels(records))
        val ranked = content(records).ranking.map { it.level }
        assertEquals(listOf(TopicLevel.WEAKEST, TopicLevel.HIGH, TopicLevel.WEAKEST), ranked)
    }

    @Test
    fun allLearnedIsDoneAndLearnedDoesNotCountAsPending() {
        val records = List(4) { entry("a", learned = true) } + entry("b", learned = true) + entry("b")

        val topics = content(records).topics

        assertEquals(listOf(0, 1, 0), topics.map { it.pending })
        assertEquals(listOf(TopicLevel.DONE, TopicLevel.MEDIUM, TopicLevel.NONE), topics.map { it.level })
    }

    @Test
    fun tieGoesToMostRecentPending() {
        val older = List(3) { entry("a", createdOn = "2026-12-01") }
        val newer = List(3) { entry("b", createdOn = "2026-12-02") }
        // Öğrenilen yeni kayıt eşitliği etkilemez.
        val learned = entry("a", createdOn = "2026-12-20", learned = true)

        assertEquals(TopicLevel.WEAKEST, levels(listOf(learned) + newer + older)[1])
        assertEquals(listOf("b", "a"), rankedIds(listOf(learned) + newer + older))
    }

    @Test
    fun sameDayTieGoesToTheNewestPendingEntry() {
        // Liste yeniden eskiye: en yeni yanlış "b" konusunda.
        val records = listOf(entry("a", learned = true), entry("b")) + entries(3, "a") + entries(2, "b")

        assertEquals(listOf(TopicLevel.HIGH, TopicLevel.WEAKEST), levels(records).take(2))
        assertEquals(listOf("b", "a"), rankedIds(records))
    }

    @Test
    fun unknownAndMissingTopicsAreIgnored() {
        val records = entries(5, "yok") + List(5) { entry(topicId = null) } + entry("b")

        assertEquals(listOf(0, 1, 0), content(records).topics.map { it.pending })
        assertEquals(listOf("b"), rankedIds(records))
    }

    @Test
    fun rankingCoversAllSubjectsMostFirst() {
        val ranking = content(entries(1, "a") + entries(5, "c", Subject.SCIENCE) + entries(2, "b")).ranking

        assertEquals(listOf("c" to 5, "b" to 2, "a" to 1), ranking.map { it.ref.topic.id to it.pending })
    }

    @Test
    fun pendingWithoutKnownTopicIsCountedPerSubject() {
        val records =
            entries(2, "yok") + entry(topicId = null) + entry(topicId = null, subject = null) +
                entry(topicId = null, subject = Subject.SCIENCE, learned = true) + entry("b")

        assertEquals(mapOf(Subject.MATH to 3, null to 1, Subject.SCIENCE to 0), content(records).unassigned)
        assertEquals(emptyMap<Subject?, Int>(), content(entries(3, "a")).unassigned)
    }
}
