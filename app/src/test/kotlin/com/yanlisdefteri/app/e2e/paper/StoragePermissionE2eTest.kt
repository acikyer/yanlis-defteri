package com.yanlisdefteri.app.e2e.paper

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Environment
import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowEnvironment
import java.io.File

/** Depolama izni yalnız Android 8-9'da istenir; API 34 emülatörde bu düğmeler görünmez. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [28])
open class StoragePermissionE2eTest : PaperE2eTest() {
    protected fun askToSave(canAskAgain: Boolean): File {
        ShadowEnvironment.setExternalStorageState(Environment.MEDIA_MOUNTED)
        shadowOf(context.packageManager)
            .setShouldShowRequestPermissionRationale(Manifest.permission.WRITE_EXTERNAL_STORAGE, canAskAgain)
        openPaper(app.entries.take(1))
        val file = awaitNewPdf { click("Önizle") }
        click("PDF")
        answer(PackageManager.PERMISSION_DENIED)
        waitText("Depolama izni verilmeden kaydedilemez.")
        return file
    }

    private fun answer(result: Int) {
        val activity = resumedActivity()
        compose.runOnUiThread {
            val request = shadowOf(activity).lastRequestedPermission
            assertEquals(listOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), request.requestedPermissions.toList())
            // Çerçeve yanıtı iletirken bu bayrağı indirir; indirilmezse ikinci istek hiç sorulmaz.
            val pending = Activity::class.java.getDeclaredField("mHasCurrentPermissionsRequest")
            pending.isAccessible = true
            pending.setBoolean(activity, false)
            activity.onRequestPermissionsResult(request.requestCode, request.requestedPermissions, intArrayOf(result))
        }
        compose.waitForIdle()
    }

    @Test
    @Covers("ONI-08", "ONI-04")
    fun allowAsksAgainAndThenThePdfIsSaved() {
        val file = askToSave(canAskAgain = true)

        val first = shadowOf(resumedActivity()).lastRequestedPermission

        click("İzin ver")
        assertNotSame(first, shadowOf(resumedActivity()).lastRequestedPermission)
        shadowOf(context).grantPermissions(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        answer(PackageManager.PERMISSION_GRANTED)

        waitText("PDF kaydedildi: İndirilenler/Yanlış defteri")
        @Suppress("DEPRECATION")
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        assertArrayEquals(file.readBytes(), File(downloads, "Yanlış defteri/${file.name}").readBytes())
    }

    @Test
    @Covers("ONI-09")
    fun blockedPermissionOpensTheAppSettings() {
        askToSave(canAskAgain = false)
        val activity = shadowOf(resumedActivity())

        click("Ayarları aç")

        val started = activity.nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, started.action)
        assertEquals("package:${context.packageName}", started.dataString)
    }
}
