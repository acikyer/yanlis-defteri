package com.yanlisdefteri.app.ui.notebook

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

val TURKISH: Locale = Locale.forLanguageTag("tr-TR")

/** Harf harf küçültür ki vurgu konumu kaymasın; aramada i ile ı aynı sayılır. */
fun foldTurkish(text: String): String =
    String(CharArray(text.length) { text[it].toString().lowercase(TURKISH).first() }).replace('ı', 'i')

fun queryWords(query: String): List<String> = foldTurkish(query).split(Regex("\\s+")).filter { it.isNotEmpty() }

fun searchFields(
    question: NotebookQuestion,
    reasonLabel: (MistakeReason) -> String,
): List<String> =
    listOfNotNull(
        question.subject.shortName,
        question.subject.displayName,
        question.topicName,
        question.bookName,
        question.testName,
        question.reason?.let(reasonLabel),
    )

/** Her kelime alanlardan en az birinde geçmeli; boş sorgu sonuç vermez. */
fun searchQuestions(
    questions: List<NotebookQuestion>,
    query: String,
    reasonLabel: (MistakeReason) -> String,
): List<NotebookQuestion> {
    val words = queryWords(query)
    if (words.isEmpty()) return emptyList()
    return questions
        .filter { question ->
            val fields = searchFields(question, reasonLabel).map(::foldTurkish)
            words.all { word -> fields.any { word in it } }
        }.newestFirst()
}

fun matchRanges(
    text: String,
    query: String,
): List<IntRange> {
    val folded = foldTurkish(text)
    return queryWords(query).flatMap { word ->
        generateSequence(folded.indexOf(word).takeIf { it >= 0 }) { previous ->
            folded.indexOf(word, previous + word.length).takeIf { it >= 0 }
        }.map { it until it + word.length }.toList()
    }
}

sealed interface ReviewStatus {
    data object Learned : ReviewStatus

    data object Today : ReviewStatus

    data object Tomorrow : ReviewStatus

    data class InDays(
        val days: Int,
    ) : ReviewStatus
}

fun reviewStatus(
    question: NotebookQuestion,
    today: LocalDate,
): ReviewStatus? {
    val days = question.nextReviewOn?.let { ChronoUnit.DAYS.between(today, it).toInt() }
    return when {
        question.learned -> ReviewStatus.Learned
        days == null -> null
        days <= 0 -> ReviewStatus.Today
        days == 1 -> ReviewStatus.Tomorrow
        else -> ReviewStatus.InDays(days)
    }
}

private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", TURKISH)
private val dayMonthYear = DateTimeFormatter.ofPattern("d MMMM yyyy", TURKISH)

/** Yıl yalnız bu yıldan farklıysa yazılır. */
fun formatDay(
    day: LocalDate,
    today: LocalDate,
): String = day.format(if (day.year == today.year) dayMonth else dayMonthYear)
