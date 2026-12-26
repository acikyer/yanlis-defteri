package com.yanlisdefteri.app.ui.scan

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.scan.DetectedCode
import com.yanlisdefteri.app.scan.ScanState
import com.yanlisdefteri.app.scan.ScanViewModel
import com.yanlisdefteri.app.scan.ScannedQuestion
import com.yanlisdefteri.app.scan.ScannedQuestions
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.qr.QrPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.time.LocalDate

private class OneQuestion : ScannedQuestions {
    val records = mutableListOf<String>()

    override suspend fun find(id: String) = ScannedQuestion(id, "Olasılık", "Banka", LocalDate.of(2026, 12, 25), File("yok"))

    override suspend fun record(
        id: String,
        solved: Boolean,
    ): Boolean {
        records += id
        return true
    }
}

@RunWith(AndroidJUnit4::class)
class ScanRouteTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val application: Application = ApplicationProvider.getApplicationContext()
    private var requests = 0
    private var canAskAgain = true
    private var closed = 0
    private val questions = OneQuestion()
    private val model = ScanViewModel(questions)

    private val registry =
        object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                assertEquals(Manifest.permission.CAMERA, input)
                requests++
                shadowOf(application.packageManager)
                    .setShouldShowRequestPermissionRationale(Manifest.permission.CAMERA, canAskAgain)
                dispatchResult(requestCode, false)
            }
        }

    @Before
    fun hasCamera() {
        shadowOf(application.packageManager).setSystemFeature(PackageManager.FEATURE_CAMERA_ANY, true)
    }

    @Test
    fun asksOnEntryThenOffersToAskAgainAndFinallySettings() {
        show()
        compose.onNodeWithText("İzin ver").assertIsDisplayed()
        assertEquals(1, requests)

        canAskAgain = false
        compose.onNodeWithText("İzin ver").performClick()
        compose.onNodeWithText("Ayarları aç").performClick()

        assertEquals(2, requests)
        val opened = shadowOf(compose.activity).nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, opened.action)
        assertEquals("package:${application.packageName}", opened.dataString)
    }

    @Test
    fun saysWhenDeviceHasNoCamera() {
        shadowOf(application.packageManager).setSystemFeature(PackageManager.FEATURE_CAMERA_ANY, false)

        show()

        compose.onNodeWithText("Kamera yok").assertIsDisplayed()
        assertEquals(0, requests)
    }

    @Test
    fun systemBackLeavesTheQuestionWithoutRecording() {
        show()
        compose.runOnUiThread { model.onCodes(listOf(DetectedCode(QrPayload.encode("7"), emptyList()))) }
        compose.waitForIdle()
        assertTrue(model.state.value is ScanState.Found)

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()

        assertEquals(ScanState.Searching(), model.state.value)
        assertEquals(emptyList<String>(), questions.records)
        assertEquals(0, closed)
    }

    private fun show() {
        val owner =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry = registry
            }
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                YanlisDefteriTheme { ScanRoute(model, onClose = { closed++ }, onOpenQuestion = {}) }
            }
        }
    }
}
