package com.yanlisdefteri.app.review.reminder

import com.yanlisdefteri.app.review.ReviewProgress
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderTimeTest {
    private val istanbul = ZoneId.of("Europe/Istanbul")
    private val berlin = ZoneId.of("Europe/Berlin")
    private val evening = LocalTime.of(18, 0)

    private fun at(
        text: String,
        zone: ZoneId = istanbul,
    ): ZonedDateTime = LocalDateTime.parse(text).atZone(zone)

    @Test
    fun laterTimeIsToday() {
        assertEquals(at("2026-12-25T18:00"), nextReminderAt(at("2026-12-25T09:30"), evening))
    }

    @Test
    fun exactAndPastTimeMoveToTomorrow() {
        assertEquals(at("2026-12-26T18:00"), nextReminderAt(at("2026-12-25T18:00"), evening))
        assertEquals(at("2027-01-01T18:00"), nextReminderAt(at("2026-12-31T22:00"), evening))
    }

    @Test
    fun midnightIsHandled() {
        assertEquals(at("2026-12-26T00:00"), nextReminderAt(at("2026-12-25T23:59"), LocalTime.MIDNIGHT))
        assertEquals(at("2026-12-27T00:00"), nextReminderAt(at("2026-12-26T00:00"), LocalTime.MIDNIGHT))
    }

    @Test
    fun daylightSavingKeepsWallClock() {
        val spring = at("2027-03-27T18:00", berlin)
        val next = nextReminderAt(spring, evening)

        assertEquals(at("2027-03-28T18:00", berlin), next)
        assertEquals(Duration.ofHours(23), Duration.between(spring, next))
        assertEquals(
            Duration.ofHours(25),
            Duration.between(at("2027-10-30T18:00", berlin), nextReminderAt(at("2027-10-30T18:00", berlin), evening)),
        )
    }

    @Test
    fun timeInsideSpringGapShiftsForward() {
        val time = LocalTime.of(2, 30)

        assertEquals(at("2027-03-28T03:30", berlin), nextReminderAt(at("2027-03-28T01:00", berlin), time))
    }

    @Test
    fun countIsLimitedByDueAndRemainingGoal() {
        assertEquals(6, reminderCount(ReviewProgress(dueCount = 20, doneToday = 4), 10))
        assertEquals(2, reminderCount(ReviewProgress(dueCount = 2, doneToday = 0), 10))
        assertEquals(0, reminderCount(ReviewProgress(dueCount = 5, doneToday = 12), 10))
        assertEquals(0, reminderCount(ReviewProgress(dueCount = 0, doneToday = 0), 10))
    }
}
