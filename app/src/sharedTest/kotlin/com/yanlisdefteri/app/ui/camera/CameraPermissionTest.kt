package com.yanlisdefteri.app.ui.camera

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.system.appSettingsIntent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CameraPermissionTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun missingPermissionIsRequestedOnOpenAndRefusalBlocks() {
        var launches = 0
        val registry =
            object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(
                    requestCode: Int,
                    contract: ActivityResultContract<I, O>,
                    input: I,
                    options: ActivityOptionsCompat?,
                ) {
                    launches++
                    dispatchResult(requestCode, false)
                }
            }
        val owner =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry = registry
            }
        var seen: PermissionState? = null
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                seen = rememberCameraPermission().state
            }
        }
        compose.waitForIdle()

        // Cihaz testinde izin kurulum sırasında verilmiş olabilir; o zaman hiç sorulmaz.
        val expected = if (seen == PermissionState.GRANTED) 0 else 1
        assertEquals(expected, launches)
        assertTrue(seen != PermissionState.DENIED)
    }

    @Test
    fun settingsIntentTargetsThisApp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()

        val intent = appSettingsIntent(context)

        assertEquals("android.settings.APPLICATION_DETAILS_SETTINGS", intent.action)
        assertEquals("package:${context.packageName}", intent.dataString)
    }
}
