package com.yanlisdefteri.app.ui.notebook

import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.notebook.DateFilter
import com.yanlisdefteri.core.notebook.EntryFilter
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
fun EntryFilter.encode(): ArrayList<String> {
    val entries = ArrayList<String>()
    subject?.let { entries.add("$SUBJECT=${it.name}") }
    topicIds.forEach { entries.add("$TOPIC=$it") }
    book?.let { entries.add("$BOOK=$it") }
    test?.let { entries.add("$TEST=$it") }
    reasons.forEach { entries.add("$REASON=${it.name}") }
    when (val date = date) {
        DateFilter.All -> Unit
        DateFilter.ThisWeek -> entries.add("$DATE=$WEEK")
        DateFilter.ThisMonth -> entries.add("$DATE=$MONTH")
        is DateFilter.Custom -> entries.add("$DATE=${date.from?.toString().orEmpty()}/${date.to?.toString().orEmpty()}")
    }
    return entries
}

fun decodeFilter(entries: List<String>): EntryFilter {
    val values = entries.groupBy({ it.substringBefore('=') }, { it.substringAfter('=') })
    return EntryFilter(
        subject = values[SUBJECT]?.first()?.let(Subject::valueOf),
        topicIds = values[TOPIC].orEmpty().toSet(),
        book = values[BOOK]?.first(),
        test = values[TEST]?.first(),
        date = decodeDate(values[DATE]?.first()),
        reasons = values[REASON].orEmpty().map(MistakeReason::valueOf).toSet(),
    )
}

private fun decodeDate(value: String?): DateFilter =
    when (value) {
        null -> DateFilter.All
        WEEK -> DateFilter.ThisWeek
        MONTH -> DateFilter.ThisMonth
        else -> DateFilter.Custom(decodeDay(value.substringBefore('/')), decodeDay(value.substringAfter('/')))
    }

private fun decodeDay(value: String): LocalDate? = value.ifEmpty { null }?.let(LocalDate::parse)
