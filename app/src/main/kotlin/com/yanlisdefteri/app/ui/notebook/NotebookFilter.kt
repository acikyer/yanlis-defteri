package com.yanlisdefteri.app.ui.notebook

import com.yanlisdefteri.core.model.Subject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

sealed interface DateFilter {
    data object All : DateFilter

    data object ThisWeek : DateFilter

    data object ThisMonth : DateFilter

    data class Range(
        val start: LocalDate,
        val end: LocalDate,
    ) : DateFilter
}

data class NotebookFilter(
    val subject: Subject? = null,
    val topicIds: Set<String> = emptySet(),
    val bookName: String? = null,
    val testName: String? = null,
    val date: DateFilter = DateFilter.All,
    val reasons: Set<MistakeReason> = emptySet(),
) {
    val isActive: Boolean get() = this != NotebookFilter()
}

fun NotebookFilter.matches(
    question: NotebookQuestion,
    today: LocalDate,
): Boolean =
    (subject == null || question.subject == subject) &&
        (topicIds.isEmpty() || question.topicId in topicIds) &&
        (bookName == null || question.bookName == bookName) &&
        (testName == null || question.testName == testName) &&
        (reasons.isEmpty() || question.reason in reasons) &&
        date.contains(question.addedOn, today)

fun DateFilter.contains(
    day: LocalDate,
    today: LocalDate,
): Boolean =
    when (this) {
        DateFilter.All -> {
            true
        }

        DateFilter.ThisWeek -> {
            val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            day in monday..monday.plusDays(DayOfWeek.entries.size - 1L)
        }

        DateFilter.ThisMonth -> {
            day.year == today.year && day.month == today.month
        }

        is DateFilter.Range -> {
            day in start..end
        }
    }

/** En yeni üstte. */
fun NotebookFilter.apply(
    questions: List<NotebookQuestion>,
    today: LocalDate,
): List<NotebookQuestion> = questions.filter { matches(it, today) }.newestFirst()

fun List<NotebookQuestion>.newestFirst(): List<NotebookQuestion> =
    sortedWith(compareByDescending<NotebookQuestion> { it.addedOn }.thenByDescending { it.id })

/** Sorusu olmayan ders listede yer almaz. */
fun subjectCounts(questions: List<NotebookQuestion>): List<Pair<Subject, Int>> {
    val counts = questions.groupingBy { it.subject }.eachCount()
    return Subject.entries.mapNotNull { subject -> counts[subject]?.let { subject to it } }
}

fun NotebookFilter.withSubject(
    newSubject: Subject?,
    questions: List<NotebookQuestion>,
): NotebookFilter {
    if (newSubject == null) return copy(subject = null)
    val ownTopics = questions.filter { it.subject == newSubject }.mapNotNull { it.topicId }.toSet()
    return copy(subject = newSubject, topicIds = topicIds intersect ownTopics)
}

fun NotebookFilter.withBook(newBook: String?): NotebookFilter =
    if (newBook == bookName) this else copy(bookName = newBook, testName = null)

fun topicOptions(
    questions: List<NotebookQuestion>,
    subject: Subject?,
): List<NotebookTopic> =
    questions
        .filter { subject == null || it.subject == subject }
        .sortedBy { it.subject }
        .mapNotNull { question ->
            val id = question.topicId ?: return@mapNotNull null
            question.topicName?.let { NotebookTopic(id, it) }
        }.distinctBy { it.id }

fun bookOptions(questions: List<NotebookQuestion>): List<String> = questions.mapNotNull { it.bookName }.distinct().sorted()

fun testOptions(
    questions: List<NotebookQuestion>,
    bookName: String?,
): List<String> =
    questions
        .filter { bookName == null || it.bookName == bookName }
        .mapNotNull { it.testName }
        .distinct()
        .sorted()
