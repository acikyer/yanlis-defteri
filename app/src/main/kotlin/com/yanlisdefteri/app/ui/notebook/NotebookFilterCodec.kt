package com.yanlisdefteri.app.ui.notebook

import com.yanlisdefteri.core.model.Subject
import java.time.LocalDate

private const val SUBJECT = "subject"
private const val TOPIC = "topic"
private const val BOOK = "book"
private const val TEST = "test"
private const val DATE = "date"
private const val REASON = "reason"
private const val WEEK = "week"
private const val MONTH = "month"

/** Dönme ve süreç ölümü için Bundle'a sığan düz liste. */
fun NotebookFilter.encode(): ArrayList<String> {
    val entries = ArrayList<String>()
    subject?.let { entries.add("$SUBJECT=${it.name}") }
    topicIds.forEach { entries.add("$TOPIC=$it") }
    bookName?.let { entries.add("$BOOK=$it") }
    testName?.let { entries.add("$TEST=$it") }
    reasons.forEach { entries.add("$REASON=${it.name}") }
    when (date) {
        DateFilter.All -> Unit
        DateFilter.ThisWeek -> entries.add("$DATE=$WEEK")
        DateFilter.ThisMonth -> entries.add("$DATE=$MONTH")
        is DateFilter.Range -> entries.add("$DATE=${date.start}/${date.end}")
    }
    return entries
}

fun decodeFilter(entries: List<String>): NotebookFilter {
    val values = entries.groupBy({ it.substringBefore('=') }, { it.substringAfter('=') })
    return NotebookFilter(
        subject = values[SUBJECT]?.first()?.let(Subject::valueOf),
        topicIds = values[TOPIC].orEmpty().toSet(),
        bookName = values[BOOK]?.first(),
        testName = values[TEST]?.first(),
        date = decodeDate(values[DATE]?.first()),
        reasons = values[REASON].orEmpty().map(MistakeReason::valueOf).toSet(),
    )
}

private fun decodeDate(value: String?): DateFilter =
    when (value) {
        null -> DateFilter.All
        WEEK -> DateFilter.ThisWeek
        MONTH -> DateFilter.ThisMonth
        else -> DateFilter.Range(LocalDate.parse(value.substringBefore('/')), LocalDate.parse(value.substringAfter('/')))
    }
