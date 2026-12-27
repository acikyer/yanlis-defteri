package com.yanlisdefteri.app.testing.samples

import com.yanlisdefteri.core.model.Subject
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class SampleReview(
    val step: Int,
    val streak: Int,
    val due: LocalDate,
    val learned: Boolean,
)

data class SampleEntry(
    val id: Int,
    val subject: Subject,
    val topic: String,
    val book: String,
    val test: Int,
    val questionNo: Int,
    val reason: String,
    val addedOn: LocalDate,
    val askTeacher: Boolean,
    val review: SampleReview,
)

/** Testlerin veritabanını dolduracağı sabit defter: her derste 8, toplam 48 soru. */
class SampleNotebook(
    clock: Clock = fixedClock,
) {
    val today: LocalDate = LocalDate.now(clock)
    val entries: List<SampleEntry> = List(SIZE, ::entry)

    private fun entry(index: Int): SampleEntry {
        val subject = Subject.entries[index % Subject.entries.size]
        val round = index / Subject.entries.size
        val subjectTopics = topics.getValue(subject)
        return SampleEntry(
            id = index + 1,
            subject = subject,
            topic = subjectTopics[round % subjectTopics.size],
            book = books[index % books.size],
            test = 1 + round,
            questionNo = 1 + index % 12,
            reason = reasons[index % reasons.size],
            addedOn = today.minusDays(index.toLong()),
            askTeacher = index % ASK_EVERY == 0,
            review = review(index),
        )
    }

    // Tekrar aralıkları 1, 3, 7, 14, 30 gün; gecikmiş, bugünkü ve ileri tarihli kayıt birlikte bulunur.
    private fun review(index: Int): SampleReview {
        val step = index % intervals.size
        val streak = minOf(step, LEARNED_AFTER)
        val due = today.plusDays((index % DUE_CYCLE - 1L) * intervals[step])
        return SampleReview(step, streak, due, learned = streak >= LEARNED_AFTER)
    }

    companion object {
        const val SIZE = 48
        private const val ASK_EVERY = 9
        private const val LEARNED_AFTER = 3
        private const val DUE_CYCLE = 4
        private val intervals = listOf(1, 3, 7, 14, 30)

        val fixedClock: Clock = Clock.fixed(Instant.parse("2026-12-26T09:00:00Z"), ZoneId.of("Europe/Istanbul"))
        val books = listOf("Deneme Defteri A", "Konu Testleri B", "Yaprak Test C")
        val reasons = listOf("Dikkatsizlik", "Konuyu bilmiyorum", "İşlem hatası", "Soruyu yanlış okudum", "Süre yetmedi")
        val topics: Map<Subject, List<String>> =
            mapOf(
                Subject.MATH to listOf("Üçgenler", "Üslü İfadeler", "Olasılık"),
                Subject.SCIENCE to listOf("Basınç", "DNA ve Genetik Kod", "Mevsimler"),
                Subject.TURKISH to listOf("Paragraf", "Fiilimsiler", "Cümlenin Ögeleri"),
                Subject.HISTORY to listOf("Bir Kahraman Doğuyor", "Millî Uyanış"),
                Subject.RELIGION to listOf("Kader İnancı", "Zekât ve Sadaka"),
                Subject.ENGLISH to listOf("Friendship", "Teen Life", "The Internet"),
            )
    }
}
