package com.yanlisdefteri.core.curriculum

import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.text.TurkishText

data class Topic(
    val id: String,
    val name: String,
)

data class CurriculumUnit(
    val id: String,
    val name: String,
    val topics: List<Topic>,
)

data class SubjectCurriculum(
    val subject: Subject,
    val units: List<CurriculumUnit>,
) {
    val topics: List<Topic> = units.flatMap { it.topics }
}

data class TopicRef(
    val subject: Subject,
    val unit: CurriculumUnit,
    val topic: Topic,
)

data class Curriculum(
    val version: Int,
    val subjects: List<SubjectCurriculum>,
) {
    private val byId: Map<String, TopicRef> =
        subjects
            .flatMap { subjectCurriculum ->
                subjectCurriculum.units.flatMap { unit ->
                    unit.topics.map { TopicRef(subjectCurriculum.subject, unit, it) }
                }
            }.associateBy { it.topic.id }

    fun topic(id: String): TopicRef? = byId[id]

    fun subject(subject: Subject): SubjectCurriculum? = subjects.firstOrNull { it.subject == subject }

    fun findSubject(name: String): Subject? {
        val key = TurkishText.matchKey(name)
        return subjects.map { it.subject }.firstOrNull { subject ->
            listOf(subject.displayName, subject.mediumName, subject.shortName)
                .any { TurkishText.matchKey(it) == key }
        }
    }

    fun findTopic(
        subject: Subject,
        name: String,
    ): TopicRef? {
        val key = TurkishText.matchKey(name)
        val topic = subject(subject)?.topics?.firstOrNull { TurkishText.matchKey(it.name) == key }
        return topic?.let { byId[it.id] }
    }
}
