package com.yanlisdefteri.app.e2e

import android.os.Build
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.system.PermissionDialog
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val TOGGLE = "Günlük bildirim"

// Her deneme ortak yardımcının 5 saniyesi kadar bekler; yavaş sanal telefonda pencere geç açılabiliyor.
private const val DIALOG_ATTEMPTS = 6

/** Gerçek izin penceresi; izin her testte sıfırdan başlar. */
@RunWith(AndroidJUnit4::class)
class ReviewGoalDeviceE2eTest : ReviewGoalE2eBase() {
    @Test
    @Covers("TEK-04")
    fun dailyNotificationTurnsOffAndAsksForTheMissingPermissionToTurnOn() {
        assumeTrue("Bildirim izni Android 13 ile geldi", Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        openGoal()
        compose.onNodeWithText(TOGGLE).assertIsOn()
        scrollClick(TOGGLE)
        compose.onNodeWithText(TOGGLE).assertIsOff()

        scrollClick(TOGGLE)

        assertTrue("İzin penceresi açılmadı", (1..DIALOG_ATTEMPTS).any { PermissionDialog.isShown() })
        PermissionDialog.grant()
        waitUntil {
            compose.onAllNodes(hasText(TOGGLE) and isOn()).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
    }
}
