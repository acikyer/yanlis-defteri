package com.yanlisdefteri.app.ui.topics

import com.yanlisdefteri.core.model.Subject
import java.text.Collator
import java.util.Locale

private val chunkPattern = Regex("\\d+|\\D+")

private fun turkishCollator(): Collator = Collator.getInstance(Locale.forLanguageTag("tr-TR"))

fun isTestNumber(name: String): Boolean = name.isNotEmpty() && name.all { it.isDigit() }

/** "62" ile "Test 62" yan yana durursa rakam olan olduğu gibi yazılır. */
fun showsAsTestNumber(
    name: String,
    testNames: Collection<String>,
): Boolean = isTestNumber(name) && "Test $name" !in testNames

/** Kitap adı süzme anahtarı olduğu için olduğu gibi gruplanır. */
fun bookSummaries(records: List<MistakeRecord>): List<BookSummary> {
    val byName = turkishCollator()
    return records
        .filter { !it.bookName.isNullOrBlank() }
        .groupBy { it.bookName.orEmpty() }
        .map { (name, own) -> bookSummary(name, own) }
        .sortedWith(compareByDescending<BookSummary> { it.total }.thenComparator { a, b -> byName.compare(a.name, b.name) })
}

private fun bookSummary(
    name: String,
    records: List<MistakeRecord>,
): BookSummary {
    val named = records.mapNotNull { record -> record.testName?.takeIf { it.isNotBlank() } }
    val tests = named.groupingBy { it }.eachCount().map { (test, count) -> TestCount(test, count) }
    return BookSummary(
        name = name,
        total = records.size,
        subjects = subjectsByFrequency(records),
        tests = tests.sortedWith(compareByDescending<TestCount> { it.count }.then(naturalTestOrder())),
        withoutTest = records.size - named.size,
    )
}

private fun subjectsByFrequency(records: List<MistakeRecord>): List<Subject> =
    records
        .mapNotNull { it.subject }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedWith(compareByDescending<Map.Entry<Subject, Int>> { it.value }.thenBy { it.key })
        .map { it.key }

/** "Test 9", "Test 10"dan önce gelir; yalnız rakam olan ad "Test N" gibi sıralanır. */
private fun naturalTestOrder(): Comparator<TestCount> {
    val collator = turkishCollator().apply { strength = Collator.SECONDARY }

    fun chunks(name: String): List<String> {
        val label = if (isTestNumber(name)) "Test $name" else name
        return chunkPattern.findAll(label).map { it.value }.toList()
    }
    return Comparator { a, b ->
        val first = chunks(a.name)
        val second = chunks(b.name)
        val difference =
            first
                .zip(second)
                .map { (x, y) -> compareChunks(x, y, collator) }
                .firstOrNull { it != 0 }
        difference ?: first.size.compareTo(second.size).takeIf { it != 0 } ?: a.name.compareTo(b.name)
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
