package com.yanlisdefteri.app.e2e.paper

import android.Manifest
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** Karekod ekranının kamera karesi gerektirmeyen satırları. */
@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class ScanE2eTest : PaperE2eTest() {
    @Before
    fun phoneHasACamera() {
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_CAMERA_ANY, true)
    }

    private fun openScanner() {
        tab("Ana ekran")
        tap("Karekod oku")
        waitDescription("Kapat")
    }

    private fun allow() = shadowOf(context).grantPermissions(Manifest.permission.CAMERA)

    // Gezinme girdilerinin modelleri kitaplığın iç haritalarındadır; sınıf adına bağlanmadan aranır.
    @Test
    @Covers("KRK-01")
    fun closeReturnsHome() {
        allow()
        launchHome()
        openScanner()

        tap("Kapat")

        shown("A4 hazırla")
        shown("Süreli deneme")
    }

    @Test
    @Covers("KRK-07")
    fun allowButtonAsksForTheCameraPermissionAgain() {
        shadowOf(context.packageManager).setShouldShowRequestPermissionRationale(Manifest.permission.CAMERA, true)
        launchHome()
        openScanner()
        val activity = shadowOf(resumedActivity())
        activity.clearNextStartedActivities()
        denyPending()
        waitText("İzin ver")

        click("İzin ver")

        assertEquals(listOf(Manifest.permission.CAMERA), activity.lastRequestedPermission.requestedPermissions.toList())
    }

    @Test
    @Covers("KRK-08")
    fun blockedPermissionOpensTheAppSettings() {
        launchHome()
        openScanner()
        denyPending()
        waitText("Ayarları aç")
        val activity = shadowOf(resumedActivity())

        click("Ayarları aç")

        val started = activity.nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, started.action)
        assertEquals("package:${context.packageName}", started.dataString)
    }

    private fun denyPending() {
        val activity = resumedActivity()
        compose.runOnUiThread {
            val request = shadowOf(activity).lastRequestedPermission
            activity.onRequestPermissionsResult(
                request.requestCode,
                request.requestedPermissions,
                IntArray(request.requestedPermissions.size) { PackageManager.PERMISSION_DENIED },
            )
        }
        compose.waitForIdle()
    }
}
