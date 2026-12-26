package com.yanlisdefteri.app.ui.paper

import android.Manifest
import android.app.Application
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.paper.PaperPdf
import com.yanlisdefteri.app.testing.FakeRenderer
import com.yanlisdefteri.app.testing.LargeFont
import com.yanlisdefteri.app.testing.PaperFixture
import com.yanlisdefteri.app.testing.captureScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.File

@RunWith(AndroidJUnit4::class)
class PreviewPermissionTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val application: Application = ApplicationProvider.getApplicationContext()
    private var canAskAgain = false

    private val registry =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry =
                object : ActivityResultRegistry() {
                    override fun <I, O> onLaunch(
                        requestCode: Int,
                        contract: ActivityResultContract<I, O>,
                        input: I,
                        options: ActivityOptionsCompat?,
                    ) {
                        shadowOf(application.packageManager)
                            .setShouldShowRequestPermissionRationale(Manifest.permission.WRITE_EXTERNAL_STORAGE, canAskAgain)
                        dispatchResult(requestCode, false)
                    }
                }
        }

    private fun show() {
        val fixture = PaperFixture()
        fixture.needsPermission = true
        compose.captureScreen("preview-permission") {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registry) {
                PreviewDestination(fixture.dependencies, fixedIds = emptyList(), onBack = {}, onPrint = {})
            }
        }
    }

    @Test
    fun permanentDenialOffersAppSettings() {
        show()
        compose.onNodeWithText("Ayarları aç").assertDoesNotExist()

        compose.onNodeWithText("PDF").performClick()
        compose
            .onNodeWithText("Ayarları aç")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        val opened = shadowOf(compose.activity).nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, opened.action)
        assertEquals("package:${application.packageName}", opened.dataString)
    }

    @Test
    fun firstDenialDoesNotOfferSettings() {
        canAskAgain = true
        show()

        compose.onNodeWithText("PDF").performClick()

        compose.onNodeWithText("Depolama izni verilmeden kaydedilemez.").assertIsDisplayed()
        compose.onNodeWithText("Ayarları aç").assertDoesNotExist()
    }

    @Test
    fun blockedAndBrokenStatesFitLargeFont() {
        val ready = PreviewContent.Ready(PaperPdf(File("sayfa.pdf"), "Matematik.pdf", 1, 1L), 1, 0)
        var content by mutableStateOf<PreviewContent>(ready)
        val actions = PreviewActions({}, {}, {}, {}, {}, {}, {})
        compose.captureScreen("preview-permission-blocked-large-font") {
            LargeFont {
                val message = PreviewMessage.PermissionDenied(blocked = true).takeIf { content == ready }
                PreviewScreen(PreviewState(content, message = message), FakeRenderer(), actions)
            }
        }
        compose.onNodeWithText("Ayarları aç").performScrollTo().assertIsDisplayed()

        compose.runOnUiThread { content = PreviewContent.Failed(BrokenImage.Question(2, "Üçgenler")) }

        compose.onNodeWithText("2. sorunun (Üçgenler)", substring = true).performScrollTo().assertIsDisplayed()
    }
}
