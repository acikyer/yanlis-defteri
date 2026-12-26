package com.yanlisdefteri.app.ui.notebook

import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.curriculum.Topic
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.notebook.EntryFilter
import com.yanlisdefteri.core.text.TurkishText
import java.time.LocalDate

val EntryFilter.isActive: Boolean get() = this != EntryFilter()

/** Süzme çekirdektedir; sorular verilen sırayla döner. */
fun EntryFilter.matching(
    questions: List<NotebookQuestion>,
    today: LocalDate,
): List<NotebookQuestion> {
    val ids = apply(questions.map { it.entry }, today).mapTo(HashSet()) { it.id }
    return questions.filter { it.id in ids }
}

/** Sorusu olmayan ders listede yer almaz. */
fun subjectCounts(questions: List<NotebookQuestion>): List<Pair<Subject, Int>> {
    val counts = questions.groupingBy { it.subject }.eachCount()
    return Subject.entries.mapNotNull { subject -> counts[subject]?.let { subject to it } }
}

private fun Curriculum.topicsOf(subject: Subject): List<Topic> = subject(subject)?.topics.orEmpty()

fun EntryFilter.withSubject(
    newSubject: Subject?,
    questions: List<NotebookQuestion>,
    curriculum: Curriculum,
): EntryFilter {
    if (newSubject == null) return copy(subject = null)
    val ownTopics = topicOptions(questions, newSubject, curriculum) + curriculum.topicsOf(newSubject)
    return copy(subject = newSubject, topicIds = topicIds intersect ownTopics.map { it.id }.toSet())
}

fun EntryFilter.withBook(newBook: String?): EntryFilter = if (newBook == book) this else copy(book = newBook, test = null)

/** Seçili konu, sorusu kalmasa da listededir; adı konu listesinden alınır. */
fun topicOptions(
    questions: List<NotebookQuestion>,
    subject: Subject?,
    curriculum: Curriculum,
    selected: Set<String> = emptySet(),
): List<Topic> {
    val used =
        questions
            .filter { subject == null || it.subject == subject }
            .sortedBy { it.subject }
            .mapNotNull { question ->
                val id = question.topicId ?: return@mapNotNull null
                val name = question.topicName ?: curriculum.topic(id)?.topic?.name
                name?.let { Topic(id, it) }
            }.distinctBy { it.id }
    val missing = selected - used.mapTo(HashSet()) { it.id }
    return used + missing.map { curriculum.topic(it)?.topic ?: Topic(it, it) }
}

fun bookOptions(questions: List<NotebookQuestion>): List<String> = nameOptions(questions.mapNotNull { it.bookName })

fun testOptions(
    questions: List<NotebookQuestion>,
    bookName: String?,
): List<String> =
    nameOptions(
        questions
            .filter { bookName == null || TurkishText.matchKey(it.entry.book) == TurkishText.matchKey(bookName) }
            .mapNotNull { it.testName },
    )

private fun nameOptions(names: List<String>): List<String> =
    names.distinctBy { TurkishText.matchKey(it) }.sortedWith(turkishNameOrder())
