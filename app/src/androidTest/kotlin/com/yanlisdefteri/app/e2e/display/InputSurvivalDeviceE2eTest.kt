package com.yanlisdefteri.app.e2e.display

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.yanlisdefteri.app.testing.system.DeviceStateRule
import org.junit.Rule
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InputSurvivalDeviceE2eTest : InputSurvivalCases() {
    @get:Rule(order = -2)
    val deviceState = DeviceStateRule()

    override val display =
        object : DisplayChanger {
            override fun apply(change: DisplayChange) =
                when (change) {
                    DisplayChange.LANDSCAPE -> deviceState.rotateLeft()
                    DisplayChange.DARK_THEME -> deviceState.darkMode(true)
                    DisplayChange.LARGE_FONT -> deviceState.fontScale()
                }

            override fun revert(change: DisplayChange) =
                when (change) {
                    DisplayChange.LANDSCAPE -> {
                        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
                        device.setOrientationNatural()
                        device.waitForIdle()
                    }

                    DisplayChange.DARK_THEME -> {
                        deviceState.darkMode(false)
                    }

                    DisplayChange.LARGE_FONT -> {
                        deviceState.fontScale(1.0f)
                    }
                }
        }
}
