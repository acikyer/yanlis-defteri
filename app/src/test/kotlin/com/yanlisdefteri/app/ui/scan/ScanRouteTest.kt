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
import com.yanlisdefteri.app.scan.ScanViewModel
import com.yanlisdefteri.app.scan.ScannedQuestion
import com.yanlisdefteri.app.scan.ScannedQuestions
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

private object NoQuestions : ScannedQuestions {
    override suspend fun find(id: Long): ScannedQuestion? = null

    override suspend fun record(
        id: Long,
        solved: Boolean,
    ) = Unit
}

@RunWith(AndroidJUnit4::class)
class ScanRouteTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val application: Application = ApplicationProvider.getApplicationContext()
    private var requests = 0
    private var canAskAgain = true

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

    private fun show() {
        val owner =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry = registry
            }
        val model = ScanViewModel(NoQuestions)
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                YanlisDefteriTheme { ScanRoute(model, onClose = {}, onOpenQuestion = {}) }
            }
        }
    }
}
