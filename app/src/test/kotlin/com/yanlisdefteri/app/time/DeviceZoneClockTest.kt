package com.yanlisdefteri.app.time

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.AppContainer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class DeviceZoneClockTest {
    private val original = TimeZone.getDefault()

    @After
    fun tearDown() = TimeZone.setDefault(original)

    private fun travelTo(zone: String) = TimeZone.setDefault(TimeZone.getTimeZone(zone))

    @Test
    fun dayFollowsTheZoneChosenAfterTheContainerWasBuilt() {
        travelTo("Pacific/Kiritimati")
        val clock = AppContainer(ApplicationProvider.getApplicationContext<Application>()).clock
        val east = LocalDate.now(clock)

        travelTo("Pacific/Pago_Pago")

        assertEquals(ZoneId.of("Pacific/Pago_Pago"), clock.zone)
        assertNotEquals(east, LocalDate.now(clock))
    }
}
