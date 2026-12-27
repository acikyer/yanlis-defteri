package com.yanlisdefteri.app.e2e

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.testing.system.DeviceStateRule
import com.yanlisdefteri.app.testing.system.shell
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement

@RunWith(AndroidJUnit4::class)
class DeviceStateRuleTest {
    // Hiç yazılmamış yazı ölçeği ile 1.0 aynı ayardır.
    private fun read(command: String): String {
        val value = shell(command).trim()
        return if (command == FONT && value == "null") "1.0" else value
    }

    // Bazı ayarlar gecikmeli uygulanır.
    private fun assertBecomes(
        expected: String,
        command: String,
    ) {
        val deadline = SystemClock.uptimeMillis() + TIMEOUT
        while (read(command) != expected && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(PAUSE)
        assertEquals(command, expected, read(command))
    }

    /** Kuralı gerçek bir test gibi koşturur; bitince eski değerlerin geri geldiğini doğrular. */
    private fun assertRestores(
        commands: List<String>,
        change: (DeviceStateRule) -> Unit,
    ) {
        val before = commands.map(::read)
        val rule = DeviceStateRule()
        val body =
            object : Statement() {
                override fun evaluate() = change(rule)
            }

        rule.apply(body, Description.EMPTY).evaluate()

        commands.zip(before).forEach { (command, value) -> assertBecomes(value, command) }
    }

    @Test
    fun airplaneModeIsSetAndRestored() =
        assertRestores(listOf(AIRPLANE)) {
            it.airplaneMode(true)
            assertBecomes("enabled", AIRPLANE)
        }

    @Test
    fun wifiAndDataAreSetAndRestored() =
        assertRestores(listOf(WIFI, DATA)) {
            it.wifiAndData(false)
            assertBecomes("0", WIFI)
            assertBecomes("0", DATA)
        }

    @Test
    fun rotationSettingsAreRestoredEvenWhenAutoRotateWasOff() {
        val auto = read(AUTO_ROTATE)
        shell("settings put system accelerometer_rotation 0")
        try {
            assertRestores(listOf(AUTO_ROTATE, ROTATION)) {
                it.rotateLeft()
                assertBecomes("1", ROTATION)
            }
        } finally {
            shell("settings put system accelerometer_rotation $auto")
        }
    }

    @Test
    fun darkModeIsSetAndRestored() =
        assertRestores(listOf(NIGHT)) {
            it.darkMode(true)
            assertBecomes("Night mode: yes", NIGHT)
        }

    @Test
    fun fontScaleIsSetAndRestored() =
        assertRestores(listOf(FONT)) {
            it.fontScale()
            assertBecomes("2.0", FONT)
        }

    @Test
    fun fontScaleChangedTwiceStaysRestored() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val setting = read(FONT)
        val applied = context.resources.configuration.fontScale

        assertRestores(listOf(FONT)) {
            it.fontScale()
            it.fontScale(1.5f)
        }

        // Gecikmeli geri yazma eski değeri sonradan ezebilir.
        SystemClock.sleep(LATE_WRITE_WAIT)
        assertEquals(setting, read(FONT))
        assertEquals(applied, context.resources.configuration.fontScale, 0f)
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val PAUSE = 200L
        const val LATE_WRITE_WAIT = 1_000L
        const val AIRPLANE = "cmd connectivity airplane-mode"
        const val WIFI = "settings get global wifi_on"
        const val DATA = "settings get global mobile_data"
        const val AUTO_ROTATE = "settings get system accelerometer_rotation"
        const val ROTATION = "settings get system user_rotation"
        const val NIGHT = "cmd uimode night"
        const val FONT = "settings get system font_scale"
    }
}
