package com.yanlisdefteri.app.testing.system

import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry

val onRobolectric: Boolean = Build.FINGERPRINT == "robolectric"

/** Sistem izin penceresi açılmasın diye izni telefonda testten verir; Robolectric'te bir şey yapmaz. */
fun grantOnDevice(permission: String) {
    if (onRobolectric) return
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName, permission)
}
