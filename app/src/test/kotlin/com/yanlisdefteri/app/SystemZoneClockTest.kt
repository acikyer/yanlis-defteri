package com.yanlisdefteri.app

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.TimeZone

@RunWith(AndroidJUnit4::class)
class SystemZoneClockTest {
    private val original = TimeZone.getDefault()

    @After
    fun restore() = TimeZone.setDefault(original)

    @Test
    fun appClockFollowsTimeZoneChangesWhileRunning() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Istanbul"))
        val application = ApplicationProvider.getApplicationContext<YanlisDefteriApplication>()
        val clock = application.clock
        assertEquals(ZoneId.of("Europe/Istanbul"), clock.zone)

        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))

        assertEquals(ZoneId.of("America/New_York"), clock.zone)
        assertEquals(ZoneId.of("America/New_York"), ZonedDateTime.now(clock).zone)
    }
}
