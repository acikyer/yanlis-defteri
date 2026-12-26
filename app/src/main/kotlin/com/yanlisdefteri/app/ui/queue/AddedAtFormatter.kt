package com.yanlisdefteri.app.ui.queue

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TURKISH = Locale.forLanguageTag("tr-TR")
private val TIME = DateTimeFormatter.ofPattern("HH.mm", TURKISH)
private val DAY = DateTimeFormatter.ofPattern("d MMMM", TURKISH)

data class DayWords(
    val today: String,
    val yesterday: String,
)

fun formatAddedAt(
    addedAt: Instant,
    now: Instant,
    zone: ZoneId,
    words: DayWords,
): String {
    val added = addedAt.atZone(zone)
    val today = now.atZone(zone).toLocalDate()
    val day =
        when (added.toLocalDate()) {
            today -> words.today
            today.minusDays(1) -> words.yesterday
            else -> added.format(DAY)
        }
    return "$day ${added.format(TIME)}"
}
