package com.yanlisdefteri.app.ui.queue

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class AddedAtFormatterTest {
    private val istanbul = ZoneId.of("Europe/Istanbul")
    private val words = DayWords("Bugün", "Dün")
    private val now = Instant.parse("2026-12-26T15:00:00Z")

    private fun format(
        time: String,
        zone: ZoneId = istanbul,
    ) = formatAddedAt(Instant.parse(time), now, zone, words)

    @Test
    fun namesTodayYesterdayAndOlderDays() {
        assertEquals("Bugün 16.10", format("2026-12-26T13:10:00Z"))
        assertEquals("Dün 16.10", format("2026-12-25T13:10:00Z"))
        assertEquals("12 Aralık 16.10", format("2026-12-12T13:10:00Z"))
    }

    @Test
    fun dayBoundaryFollowsTheGivenZone() {
        assertEquals("Bugün 00.05", format("2026-12-25T21:05:00Z"))
        assertEquals("Dün 21.05", format("2026-12-25T21:05:00Z", ZoneId.of("UTC")))
    }
}
