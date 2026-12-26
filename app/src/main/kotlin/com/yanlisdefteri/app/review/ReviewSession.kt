package com.yanlisdefteri.app.review

import androidx.lifecycle.SavedStateHandle
import java.time.LocalDate

private const val KEY_IDS = "review_ids"
private const val KEY_INDEX = "review_index"
private const val KEY_SOLVED = "review_solved"
private const val KEY_FAILED = "review_failed"
private const val KEY_DATE = "review_date"
private const val KEY_MARKED = "review_marked"
private const val KEY_BACK = "review_back"

/** Oturumun sırası ve konumu süreç ölümünü atlatacak şekilde burada tutulur. */
internal class ReviewSession(
    private val saved: SavedStateHandle,
) {
    var cards: List<ReviewCard> = emptyList()
        private set

    val storedIds: List<String>? get() = saved.get<Array<String>>(KEY_IDS)?.toList()

    val index: Int get() = saved[KEY_INDEX] ?: 0
    val solved: Int get() = saved[KEY_SOLVED] ?: 0
    val failed: Int get() = saved[KEY_FAILED] ?: 0

    var showBack: Boolean
        get() = saved[KEY_BACK] ?: false
        set(value) {
            saved[KEY_BACK] = value
        }

    fun start(
        newCards: List<ReviewCard>,
        today: LocalDate,
    ) {
        cards = newCards
        saved[KEY_DATE] = today.toString()
        saved[KEY_INDEX] = 0
        saved[KEY_SOLVED] = 0
        saved[KEY_FAILED] = 0
        saved.remove<String>(KEY_MARKED)
        showBack = false
        storeIds()
    }

    fun restore(found: List<ReviewCard>) {
        val ids = storedIds.orEmpty()
        val byId = found.associateBy { it.questionId }
        // Açık kart silindiyse arka yüzü sıradaki karta geçmesin.
        if (ids.getOrNull(index) !in byId) showBack = false
        val present = ids.mapNotNull(byId::get)
        val position = ids.take(index).count { it in byId }
        val start = saved.get<String>(KEY_DATE)?.let(LocalDate::parse) ?: LocalDate.MAX
        // Sonuç yazılıp konum saklanamadan süreç öldüyse aynı kart ikinci kez yazılmasın.
        val (recorded, pending) = present.drop(position).partition { card -> card.lastResult?.let { it.date >= start } == true }
        cards = present.take(position) + recorded + pending
        saved[KEY_INDEX] = position
        storeIds()
        recorded.forEach { card -> card.lastResult?.let { advance(it.solved, it.date) } }
    }

    /** Bitmiş oturumun özeti yalnız son işaretin verildiği gün gösterilir. */
    fun isOver(today: LocalDate): Boolean = index >= cards.size && saved.get<String>(KEY_MARKED) != today.toString()

    fun advance(
        solved: Boolean,
        date: LocalDate,
    ) {
        saved[KEY_MARKED] = date.toString()
        val key = if (solved) KEY_SOLVED else KEY_FAILED
        saved[key] = (saved[key] ?: 0) + 1
        saved[KEY_INDEX] = index + 1
        showBack = false
    }

    /** Silinen sorunun kartı sayıma girmeden geçilir. */
    fun skip() {
        saved[KEY_INDEX] = index + 1
        showBack = false
    }

    fun clear() {
        cards = emptyList()
        saved.remove<Array<String>>(KEY_IDS)
    }

    private fun storeIds() {
        saved[KEY_IDS] = cards.map { it.questionId }.toTypedArray()
    }
}
