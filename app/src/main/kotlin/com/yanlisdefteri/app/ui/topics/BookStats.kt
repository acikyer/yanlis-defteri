package com.yanlisdefteri.app.ui.topics

import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.report.BookStats
import com.yanlisdefteri.core.report.TestCount
import com.yanlisdefteri.core.text.TurkishText
import java.text.Collator

private val chunkPattern = Regex("\\d+|\\D+")

fun isTestNumber(name: String): Boolean = name.isNotEmpty() && name.all { it.isDigit() }

/** "62" ile "Test 62" yan yana durursa rakam olan olduğu gibi yazılır. */
fun showsAsTestNumber(
    name: String,
    testNames: Collection<String>,
): Boolean {
    val label = TurkishText.matchKey("Test $name")
    return isTestNumber(name) && testNames.none { TurkishText.matchKey(it) == label }
}

fun bookSummaries(entries: List<NotebookEntry>): List<BookSummary> {
    val byBook = entries.groupBy { TurkishText.matchKey(it.book) }
    return BookStats.of(entries).map { stat ->
        BookSummary(
            name = stat.book,
            total = stat.total,
            subjects = subjectsByFrequency(byBook.getValue(TurkishText.matchKey(stat.book))),
            // core sayıları harf harf sıralar: "Test 10", "Test 9"dan önce gelir.
            tests = stat.tests.sortedWith(compareByDescending<TestCount> { it.count }.then(naturalTestOrder())),
            withoutTest = stat.total - stat.tests.sumOf { it.count },
        )
    }
}

private fun subjectsByFrequency(entries: List<NotebookEntry>): List<Subject> =
    entries
        .mapNotNull { it.subject }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedWith(compareByDescending<Map.Entry<Subject, Int>> { it.value }.thenBy { it.key })
        .map { it.key }

/** "Test 9", "Test 10"dan önce gelir; yalnız rakam olan ad "Test N" gibi sıralanır. */
private fun naturalTestOrder(): Comparator<TestCount> {
    val collator = Collator.getInstance(TurkishText.locale).apply { strength = Collator.SECONDARY }

    fun chunks(name: String): List<String> {
        val label = if (isTestNumber(name)) "Test $name" else name
        return chunkPattern.findAll(label).map { it.value }.toList()
    }
    return Comparator { a, b ->
        val first = chunks(a.test)
        val second = chunks(b.test)
        val difference =
            first
                .zip(second)
                .map { (x, y) -> compareChunks(x, y, collator) }
                .firstOrNull { it != 0 }
        difference ?: first.size.compareTo(second.size).takeIf { it != 0 } ?: a.test.compareTo(b.test)
    }
}

private fun compareChunks(
    first: String,
    second: String,
    collator: Collator,
): Int {
    val x = first.toBigIntegerOrNull()
    val y = second.toBigIntegerOrNull()
    return if (x != null && y != null) x.compareTo(y) else collator.compare(first, second)
}
