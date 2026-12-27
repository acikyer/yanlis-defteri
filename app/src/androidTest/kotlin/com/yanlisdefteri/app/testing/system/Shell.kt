package com.yanlisdefteri.app.testing.system

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice

val device: UiDevice
    get() = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

fun shell(command: String): String = device.executeShellCommand(command)
