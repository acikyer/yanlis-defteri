package com.yanlisdefteri.app.testing

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.testing.system.PermissionDialog

/** Sistem izin penceresine verilen yanıtlar. */
object PermissionAnswers {
    fun allowNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName,
            Manifest.permission.POST_NOTIFICATIONS,
        )
    }

    /** Beklemeden bakar: Compose saati UiAutomator beklerken ilerlemez, izin de hiç istenmez. */
    @Suppress("UNUSED_PARAMETER") // İmza Robolectric karşılığıyla aynıdır.
    fun isAsked(onActivity: ((Activity) -> Unit) -> Unit): Boolean = PermissionDialog.canBeDenied()

    /** Yeniden sorulup sorulmayacağına telefonda sistem karar verir; ikinci ret kalıcıdır. */
    @Suppress("UNUSED_PARAMETER") // İmza Robolectric karşılığıyla aynıdır.
    fun deny(
        onActivity: ((Activity) -> Unit) -> Unit,
        canAskAgain: Boolean,
    ) = PermissionDialog.deny()
}
