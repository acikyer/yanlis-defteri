package com.yanlisdefteri.core.report

import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.core.text.TurkishText

data class TestCount(
    val test: String,
    val count: Int,
)

/** [tests] yalnız test adı girilmiş kayıtları içerir; [total] hepsini sayar. */
data class BookStat(
    val book: String,
    val total: Int,
    val tests: List<TestCount>,
)

object BookStats {
    fun of(entries: List<NotebookEntry>): List<BookStat> {
        val names = TurkishText.comparator()
        return entries
            .filter { it.book.isNotBlank() }
            .groupBy { TurkishText.matchKey(it.book) }
            .values
            .map { group -> BookStat(group.first().book.trim(), group.size, tests(group)) }
            .sortedWith(compareByDescending<BookStat> { it.total }.thenBy(names) { it.book })
    }

    private fun tests(group: List<NotebookEntry>): List<TestCount> {
        val names = TurkishText.comparator()
        return group
            .filter { it.test.isNotBlank() }
            .groupBy { TurkishText.matchKey(it.test) }
            .values
            .map { TestCount(it.first().test.trim(), it.size) }
            .sortedWith(compareByDescending<TestCount> { it.count }.thenBy(names) { it.test })
    }
}
