package com.yanlisdefteri.app.ui.gallery

import android.Manifest
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.pdf.PdfOpenException
import com.yanlisdefteri.app.pdf.PdfPageExporter
import com.yanlisdefteri.app.pdf.PdfProblem
import com.yanlisdefteri.app.testing.FakeGallery
import com.yanlisdefteri.app.testing.FakeIntake
import com.yanlisdefteri.app.testing.FakePdfReader
import com.yanlisdefteri.app.testing.FakeSharpness
import com.yanlisdefteri.app.testing.fakeUri
import com.yanlisdefteri.app.ui.pdf.PdfPagesScreen
import com.yanlisdefteri.app.ui.pdf.PdfPagesViewModel
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowToast

/** Sistem pencerelerinin yerine geçer: her isteği kaydeder, hazır cevabı hemen döner. */
private class FakeRegistry(
    private val answer: (ActivityResultContract<*, *>, Any?) -> Any?,
) : ActivityResultRegistry(),
    ActivityResultRegistryOwner {
    val inputs = mutableListOf<Any?>()
    override val activityResultRegistry: ActivityResultRegistry = this

    override fun <I, O> onLaunch(
        requestCode: Int,
        contract: ActivityResultContract<I, O>,
        input: I,
        options: ActivityOptionsCompat?,
    ) {
        inputs += input
        dispatchResult(requestCode, answer(contract, input))
    }
}

@RunWith(AndroidJUnit4::class)
class ScreenWiringTest {
    @get:Rule
    val compose = createComposeRule()

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val intake = FakeIntake()
    private val events = mutableListOf<String>()
    private var grant = false
    private val registry =
        FakeRegistry { contract, input ->
            when (contract) {
                is ActivityResultContracts.RequestMultiplePermissions -> {
                    val permissions = (input as Array<*>).map { it as String }
                    if (grant) shadowOf(application).grantPermissions(*permissions.toTypedArray())
                    permissions.associateWith { grant }
                }

                is ActivityResultContracts.PickMultipleVisualMedia -> {
                    listOf(fakeUri(40), fakeUri(41))
                }

                else -> {
                    "content://test/yeni.pdf".toUri()
                }
            }
        }

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registry) {
                YanlisDefteriTheme { content() }
            }
        }
    }

    private fun showGallery() {
        val model =
            GalleryViewModel(
                SavedStateHandle(),
                FakeGallery(listOf(2L, 1L)),
                FakeSharpness(),
                intake,
                CoroutineScope(Dispatchers.Unconfined),
            )
        show {
            GalleryScreen(
                viewModel = model,
                onBack = { events += "back" },
                onOpenCamera = { events += "camera" },
                onPdfPicked = { events += "pdf $it" },
                onImported = { events += "imported" },
            )
        }
    }

    @Test
    fun grantingPermissionShowsThePhotos() {
        grant = true
        showGallery()

        compose.onNodeWithText("İzin ver").performClick()

        compose.onNodeWithContentDescription("Fotoğraf 2").assertIsDisplayed()
        assertEquals(
            listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED),
            (registry.inputs.single() as Array<*>).toList(),
        )
    }

    @Test
    fun refusalWithoutRationaleTurnsIntoSettingsButton() {
        showGallery()

        compose.onNodeWithText("İzin ver").performClick()
        compose.onNodeWithText("Ayarları aç").performClick()

        val started: Intent = shadowOf(application).nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, started.action)
        assertEquals("package:${application.packageName}", started.dataString)
    }

    @Test
    fun systemGalleryChoicesAreImported() {
        showGallery()

        compose.onNodeWithText("Sistem galerisinden seç").performClick()
        compose.onNodeWithText("2 fotoğrafı işle").performClick()
        compose.waitForIdle()

        assertEquals(listOf(listOf(fakeUri(40), fakeUri(41))), intake.calls.map { it.images })
        assertEquals(listOf("imported"), events)
    }

    @Test
    fun partlyUnreadableImportSaysHowMany() {
        intake.unreadable = 1
        showGallery()

        compose.onNodeWithText("Sistem galerisinden seç").performClick()
        compose.onNodeWithText("2 fotoğrafı işle").performClick()
        compose.waitForIdle()

        assertEquals("1 fotoğraf okunamadı, kalanlar eklendi.", ShadowToast.getTextOfLatestToast())
        assertEquals(listOf("imported"), events)
    }

    @Test
    fun pickedPdfIsHandedOver() {
        showGallery()

        compose.onNodeWithText("PDF’ten al").performClick()
        compose.onNodeWithContentDescription("Kamerayı aç").performClick()
        compose.onNodeWithContentDescription("Geri").performClick()

        assertEquals(listOf("pdf content://test/yeni.pdf", "camera", "back"), events)
    }

    private fun showPdf(reader: FakePdfReader) {
        val model =
            PdfPagesViewModel(
                SavedStateHandle(),
                Uri.parse("content://test/eski.pdf"),
                reader,
                PdfPageExporter(application.cacheDir, Dispatchers.Unconfined),
                intake,
                CoroutineScope(Dispatchers.Unconfined),
            )
        show {
            PdfPagesScreen(
                viewModel = model,
                onBack = { events += "back" },
                onPickAnother = { events += "another $it" },
                onImported = { events += "imported" },
            )
        }
    }

    @Test
    fun brokenPdfOffersAnotherFile() {
        showPdf(FakePdfReader(failure = PdfOpenException(PdfProblem.CORRUPT)))

        compose.onNodeWithText("Başka PDF seç").performClick()

        assertEquals(listOf("another content://test/yeni.pdf"), events)
    }

    @Test
    fun importingPagesCallsBack() {
        intake.unreadable = 1
        showPdf(FakePdfReader())

        compose.onNodeWithContentDescription("Sayfa 1").performClick()
        compose.onNodeWithContentDescription("Sayfa 2").performClick()
        compose.onNodeWithText("2 sayfadaki soruları ayır").performClick()
        compose.waitUntil { events.isNotEmpty() }

        assertEquals(listOf("imported"), events)
        assertEquals("1 sayfa okunamadı, kalanlar eklendi.", ShadowToast.getTextOfLatestToast())
    }
}
