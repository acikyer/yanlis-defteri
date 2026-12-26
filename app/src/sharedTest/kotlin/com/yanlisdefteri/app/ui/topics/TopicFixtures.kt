package com.yanlisdefteri.app.ui.topics

import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Instant

private val mathTopics =
    listOf(
        "Çarpanlar ve Katlar",
        "Üslü İfadeler",
        "Kareköklü İfadeler",
        "Veri Analizi",
        "Olasılık",
        "Cebirsel İfadeler",
        "Doğrusal Denklemler",
        "Eşitsizlikler",
        "Üçgenler",
        "Eşlik ve Benzerlik",
        "Dönüşüm Geometrisi",
        "Geometrik Cisimler",
    )

val fixtureTopics: List<TopicInfo> =
    mathTopics.map { TopicInfo(it, Subject.MATH, it) } +
        TopicInfo("Basınç", Subject.SCIENCE, "Basınç") +
        TopicInfo("Teen Life", Subject.ENGLISH, "Teen Life")

fun record(
    topicId: String? = null,
    subject: Subject? = Subject.MATH,
    book: String? = null,
    test: String? = null,
    savedAt: String = "2026-12-10T09:00:00Z",
    learned: Boolean = false,
) = MistakeRecord(topicId, subject, book, test, Instant.parse(savedAt), learned)

fun records(
    count: Int,
    topicId: String,
    subject: Subject = Subject.MATH,
    book: String? = null,
    test: String? = null,
) = List(count) { record(topicId, subject, book, test) }

private const val MATH_BOOK = "Matematik soru bankası"
private const val SCIENCE_BOOK = "Fen soru bankası"

val fixtureRecords: List<MistakeRecord> =
    records(5, "Olasılık", book = MATH_BOOK, test = "62") +
        records(4, "Cebirsel İfadeler", book = MATH_BOOK, test = "58") +
        records(3, "Üslü İfadeler", book = MATH_BOOK, test = "41") +
        records(2, "Kareköklü İfadeler", book = "Yeni nesil deneme", test = "Deneme 3") +
        records(1, "Veri Analizi", book = "Yeni nesil deneme", test = "Deneme 2") +
        records(2, "Üçgenler", book = MATH_BOOK) +
        record("Çarpanlar ve Katlar", learned = true) +
        records(4, "Basınç", Subject.SCIENCE, SCIENCE_BOOK, "20")

class FakeMistakeSource(
    records: List<MistakeRecord> = fixtureRecords,
    override val topics: List<TopicInfo> = fixtureTopics,
) : MistakeSource {
    override val records: Flow<List<MistakeRecord>> = MutableStateFlow(records)
}

fun content(
    records: List<MistakeRecord> = fixtureRecords,
    topics: List<TopicInfo> = fixtureTopics,
) = TopicsUiState.Content(
    topics = topicSummaries(topics, records),
    ranking = rankedTopics(topics, records),
    books = bookSummaries(records),
    unassigned = unassignedPending(topics, records),
)
