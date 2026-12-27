package com.yanlisdefteri.app.e2e.links

import android.Manifest
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.e2e.AppE2eTest
import com.yanlisdefteri.app.testing.Covers
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** Kamera izni yalnız gölge nesneyle okunabildiği için JVM'de koşar. */
@RunWith(AndroidJUnit4::class)
class CameraLinkE2eTest : AppE2eTest() {
    private val context: YanlisDefteriApplication get() = ApplicationProvider.getApplicationContext()

    private fun requestedPermissions(): List<String> {
        var requested = emptyList<String>()
        compose.runOnUiThread {
            val activity = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).single()
            requested =
                shadowOf(activity)
                    .lastRequestedPermission
                    ?.requestedPermissions
                    ?.toList()
                    .orEmpty()
        }
        return requested
    }

    @Test
    @Covers("ANA-03")
    fun cameraButtonAsksForPermissionThenShowsCapture() {
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_CAMERA_ANY, true)
        launchHome()

        click("Fotoğraf çek")

        compose.waitForIdle()
        assertEquals(listOf(Manifest.permission.CAMERA), requestedPermissions())
        shadowOf(context).grantPermissions(Manifest.permission.CAMERA)
        launchHome()
        click("Fotoğraf çek")
        shown("Soru çek")
    }
}
