package com.yanlisdefteri.app.e2e

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import com.yanlisdefteri.app.testing.system.NotificationShade
import com.yanlisdefteri.app.testing.system.PermissionDialog
import com.yanlisdefteri.app.testing.system.ShareSheet
import com.yanlisdefteri.app.testing.system.device
import com.yanlisdefteri.app.testing.system.shell
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 30)
class SystemUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val testPackage = InstrumentationRegistry.getInstrumentation().context.packageName

    @After
    fun leaveSystemWindows() {
        NotificationShade.close()
        device.pressHome()
    }

    private fun requestCamera() {
        // Test paketi testler arasında temizlenmediği için izin burada sıfırlanır.
        shell("pm revoke $testPackage ${Manifest.permission.CAMERA}")
        shell("pm clear-permission-flags $testPackage ${Manifest.permission.CAMERA} user-set user-fixed")
        val host = "com.yanlisdefteri.app.testing.host.PermissionHostActivity"
        context.startActivity(Intent().setClassName(testPackage, host).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        assertTrue(PermissionDialog.isShown())
    }

    private fun assertCamera(expected: Int) {
        val deadline = SystemClock.uptimeMillis() + TIMEOUT
        val read = { context.packageManager.checkPermission(Manifest.permission.CAMERA, testPackage) }
        while (read() != expected && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(PAUSE)
        assertEquals(expected, read())
    }

    // Uygulamaya bildirim izni eklememek için bildirimi test paketi gönderir.
    private fun postNotification(title: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shell("pm grant $testPackage ${Manifest.permission.POST_NOTIFICATIONS}")
        }
        val host = "com.yanlisdefteri.app.testing.host.NotificationHostActivity"
        val intent = Intent().setClassName(testPackage, host).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent.putExtra("title", title))
    }

    @Test
    fun permissionDialogCanBeGranted() {
        requestCamera()

        PermissionDialog.grant()

        assertCamera(PackageManager.PERMISSION_GRANTED)
    }

    @Test
    fun permissionDialogCanBeDenied() {
        requestCamera()

        PermissionDialog.deny()

        assertCamera(PackageManager.PERMISSION_DENIED)
    }

    @Test
    fun shareSheetIsSeenAndDismissed() {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "ornek")
        compose.activity.startActivity(Intent.createChooser(send, null))
        assertTrue(ShareSheet.isShown())

        ShareSheet.dismiss()

        assertTrue(device.wait(Until.hasObject(By.pkg(context.packageName).depth(0)), TIMEOUT))
    }

    @Test
    fun notificationCanBeFoundAndTapped() {
        postNotification("DenemeBildirimi")
        NotificationShade.open()
        assertTrue(NotificationShade.has("DenemeBildirimi"))

        NotificationShade.tap("DenemeBildirimi")

        assertTrue(device.wait(Until.hasObject(By.pkg("com.android.settings").depth(0)), TIMEOUT))
    }

    @Test
    fun clearRemovesNotifications() {
        postNotification("SilinecekBildirim")
        NotificationShade.open()
        assertTrue(NotificationShade.has("SilinecekBildirim"))

        NotificationShade.clear()

        NotificationShade.close()
        NotificationShade.open()
        assertFalse(NotificationShade.has("SilinecekBildirim"))
    }

    @Test
    fun appTextIsNotMistakenForANotificationAndClearNeedsTheShade() {
        compose.setContent { Text("GolgeDisiYazi") }
        compose.waitForIdle()

        assertFalse(NotificationShade.has("GolgeDisiYazi"))
        assertThrows(IllegalStateException::class.java) { NotificationShade.clear() }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val PAUSE = 200L
    }
}
