package com.yanlisdefteri.app.ui.topics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

private val istanbul = ZoneId.of("Europe/Istanbul")
private val today = LocalDate.of(2026, 12, 26)

class RepeatedMistakeTest {
    private fun find(records: List<MistakeRecord>) = repeatedMistake(fixtureTopics, records, today, istanbul)

    private fun saved(
        count: Int,
        topicId: String,
        at: String,
    ) = List(count) { record(topicId, savedAt = at) }

    @Test
    fun emptyOrTwoIsNotRepeated() {
        assertNull(find(emptyList()))
        assertNull(find(records(2, "Olasılık")))
    }

    @Test
    fun threeIsRepeatedAndLearnedCounts() {
        val records = records(2, "Olasılık") + record("Olasılık", learned = true)

        assertEquals(RepeatedMistake("Olasılık", "Olasılık", 3), find(records))
    }

    @Test
    fun monthEdgeFollowsTheZone() {
        // İstanbul'da 1 Aralık 00:00, UTC'de 30 Kasım 21:00'dir.
        assertEquals(3, find(saved(3, "Olasılık", "2026-11-30T21:00:00Z"))?.count)
        assertNull(find(saved(3, "Olasılık", "2026-11-30T20:59:59Z")))
        assertEquals(3, find(saved(3, "Olasılık", "2026-12-31T20:59:59Z"))?.count)
        assertNull(find(saved(3, "Olasılık", "2026-12-31T21:00:00Z")))
        assertNull(find(saved(3, "Olasılık", "2025-12-10T09:00:00Z")))
    }

    @Test
    fun mostRecordsWinsThenMostRecent() {
        val older = saved(3, "Olasılık", "2026-12-05T00:00:00Z")
        val newer = saved(3, "Üçgenler", "2026-12-06T00:00:00Z")

        assertEquals("Üçgenler", find(older + newer)?.topicId)
        assertEquals("Olasılık", find(older + newer + saved(1, "Olasılık", "2026-12-01T00:00:00Z"))?.topicId)
    }

    @Test
    fun unknownTopicsAreIgnored() {
        assertNull(find(records(5, "yok") + List(5) { record(topicId = null) }))
    }
}
