package com.yanlisdefteri.app.ui.paper

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipeLeft
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.paper.PaperPdf
import com.yanlisdefteri.app.paper.SaveResult
import com.yanlisdefteri.app.paper.image.PaperImageException
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.FakeQuestions
import com.yanlisdefteri.app.testing.Landscape
import com.yanlisdefteri.app.testing.LargeFont
import com.yanlisdefteri.app.testing.PaperFixture
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.paperQuestion
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@Suppress("TooManyFunctions") // Her test bir düğme ya da durumdur.
@RunWith(AndroidJUnit4::class)
class PreviewScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var backCount = 0
    private val shared = mutableListOf<Intent>()
    private val printed = mutableListOf<PaperPdf>()
    private var shareFails = false
    private var permissionGranted = false
    private var clock = 10_000L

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
                        dispatchResult(requestCode, permissionGranted)
                    }
                }
        }

    private fun show(
        fixture: PaperFixture,
        name: String = "preview",
        wrapper: @Composable (@Composable () -> Unit) -> Unit = { it() },
    ) {
        compose.captureScreen(name) {
            wrapper {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides registry) {
                    PreviewDestination(
                        dependencies = fixture.dependencies,
                        fixedIds = emptyList(),
                        now = { clock },
                        onBack = { backCount++ },
                        onPrint = { printed += it },
                        onShare = {
                            if (shareFails) throw ActivityNotFoundException()
                            shared += it
                        },
                    )
                }
            }
        }
    }

    private fun button(text: String) = compose.onNodeWithText(text)

    private fun page(number: Int) = compose.onNodeWithContentDescription("Sayfa $number / 3")

    @Test
    fun readyShowsPageFileAndSize() {
        val fixture = PaperFixture()
        show(fixture)

        compose.onNode(isHeading() and hasText("Önizleme")).assertIsDisplayed()
        button("Sayfa 1 / 3").assertIsDisplayed()
        button("Matematik yanlışları 25.12.2026.pdf").assertIsDisplayed()
        button("0,9 MB").assertIsDisplayed()
        page(1).assertIsDisplayed()
        compose.onNodeWithText("soru baskıda", substring = true).assertDoesNotExist()
        // Yalnız görünen sayfa ve komşusu çizilir.
        assertEquals(setOf(0, 1), fixture.renderer.calls.map { it.first }.toSet())
    }

    @Test
    fun swipingChangesThePage() {
        val fixture = PaperFixture()
        show(fixture)

        page(1).performTouchInput { swipeLeft() }
        compose.waitForIdle()

        button("Sayfa 2 / 3").assertIsDisplayed()
        page(2).assertIsDisplayed()
        assertEquals(setOf(0, 1, 2), fixture.renderer.calls.map { it.first }.toSet())
    }

    @Test
    fun doubleTapZoomsRendersSharperAndBlocksSwipe() {
        val fixture = PaperFixture()
        show(fixture)
        val normal = fixture.renderer.calls.first().second

        page(1).performTouchInput { doubleClick() }
        compose.waitForIdle()
        assertTrue(fixture.renderer.calls.any { it.first == 0 && it.second > normal })

        page(1).performTouchInput { swipeLeft() }
        button("Sayfa 1 / 3").assertIsDisplayed()
        page(1).performTouchInput { doubleClick() }
        page(1).performTouchInput { swipeLeft() }
        button("Sayfa 2 / 3").assertIsDisplayed()
    }

    @Test
    fun pinchZoomsAndAccessibilityActionZoomsOut() {
        val fixture = PaperFixture()
        show(fixture)
        val normal = fixture.renderer.calls.first().second

        page(1).performTouchInput {
            pinch(center - Offset(20f, 0f), center - Offset(200f, 0f), center + Offset(20f, 0f), center + Offset(200f, 0f))
        }
        compose.waitForIdle()
        assertTrue(fixture.renderer.calls.any { it.second > normal })

        val action =
            page(1)
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
                .single()
        assertEquals("Uzaklaştır", action.label)
        compose.runOnUiThread { action.action() }
        page(1).performTouchInput { swipeLeft() }
        button("Sayfa 2 / 3").assertIsDisplayed()
    }

    @Test
    @Covers("ONI-06")
    fun greyToggleGoesBothWays() {
        show(PaperFixture())

        assertTrue(pageHasColor())
        button("Gri baskı").assertIsOff().performClick()
        button("Gri baskı").assertIsOn()
        assertFalse(pageHasColor())
        button("Gri baskı").performClick().assertIsOff()
        assertTrue(pageHasColor())
    }

    private fun pageHasColor(): Boolean {
        compose.waitForIdle()
        val pixels = page(1).captureToImage().toPixelMap()
        return (0 until pixels.width).any { x ->
            (0 until pixels.height).any { y -> pixels[x, y].let { it.red - it.blue > 0.3f } }
        }
    }

    @Test
    @Covers("ONI-01", "ONI-02", "ONI-03")
    fun sendPrintAndBackUseTheCurrentPdf() {
        show(PaperFixture())

        button("WhatsApp’la gönder").performClick()
        button("Yazdır").performClick()
        compose.onNodeWithContentDescription("Geri").performClick()

        assertEquals("whatsapp", shared.single().action)
        assertEquals("Matematik yanlışları 25.12.2026.pdf", shared.single().getStringExtra(Intent.EXTRA_TITLE))
        assertEquals(3, printed.single().pageCount)
        assertEquals(1, backCount)
    }

    @Test
    fun doubleTapOpensOneShareAndOnePrint() {
        show(PaperFixture())

        repeat(2) { button("WhatsApp’la gönder").performClick() }
        repeat(2) { button("Yazdır").performClick() }
        assertEquals(1, shared.size)
        assertEquals(1, printed.size)

        clock += 1_000
        button("WhatsApp’la gönder").performClick()
        button("Yazdır").performClick()
        assertEquals(2, shared.size)
        assertEquals(2, printed.size)
    }

    @Test
    fun missingShareAppIsSaid() {
        shareFails = true
        show(PaperFixture())

        button("WhatsApp’la gönder").performClick()

        button("Paylaşacak uygulama bulunamadı.").assertIsDisplayed()
    }

    @Test
    @Covers("ONI-04", "ONI-05")
    fun pdfAndImagesSayWhereTheyWereSaved() {
        val fixture = PaperFixture()
        show(fixture)

        button("PDF").performClick()
        button("PDF kaydedildi: İndirilenler").assertIsDisplayed()

        fixture.exporter.result = SaveResult.Saved("Galeri", 3)
        button("Görsel").performClick()
        button("3 görsel kaydedildi: Galeri").assertIsDisplayed()

        fixture.exporter.result = SaveResult.Failed
        button("PDF").performClick()
        button("Kaydedilemedi. Yeniden dene.").assertIsDisplayed()
        assertEquals(2, fixture.exporter.savedPdfs.size)
        assertEquals(1, fixture.exporter.savedImages.size)
    }

    @Test
    fun savingDisablesActions() {
        val fixture = PaperFixture()
        val gate = CompletableDeferred<Unit>()
        fixture.exporter.gate = gate
        show(fixture)

        button("PDF").performClick()
        button("Kaydediliyor").assertIsDisplayed()
        listOf("WhatsApp’la gönder", "Yazdır", "PDF", "Görsel").forEach { button(it).assertIsNotEnabled() }

        gate.complete(Unit)
        button("PDF").assertIsEnabled()
    }

    @Test
    fun storagePermissionDeniedThenGranted() {
        val fixture = PaperFixture()
        fixture.needsPermission = true
        show(fixture)

        button("PDF").performClick()
        button("Depolama izni verilmeden kaydedilemez.").assertIsDisplayed()
        assertEquals(0, fixture.exporter.savedPdfs.size)

        permissionGranted = true
        button("Görsel").performClick()
        assertEquals(1, fixture.exporter.savedImages.size)
    }

    @Test
    fun makingShowsProgressWithDisabledButtons() {
        val fixture = PaperFixture()
        fixture.maker.gates[0] = CompletableDeferred()
        show(fixture, "preview-making")

        button("PDF hazırlanıyor").assertIsDisplayed()
        listOf("WhatsApp’la gönder", "Yazdır", "PDF", "Görsel").forEach { button(it).assertIsNotEnabled() }
    }

    @Test
    @Covers("ONI-07")
    fun makingFailureCanBeRetried() {
        val fixture = PaperFixture()
        fixture.maker.failing = true
        show(fixture, "preview-failed")
        button("PDF hazırlanamadı.").assertIsDisplayed()
        button("WhatsApp’la gönder").assertIsNotEnabled()

        fixture.maker.failing = false
        button("Yeniden dene").performClick()

        button("Sayfa 1 / 3").assertIsDisplayed()
        button("WhatsApp’la gönder").assertIsEnabled()
    }

    @Test
    fun pageRenderFailureCanBeRetried() {
        val fixture = PaperFixture()
        fixture.renderer.failing = true
        fixture.maker.pageCount = 1
        show(fixture, "preview-page-failed")
        button("Sayfa çizilemedi.").assertIsDisplayed()

        fixture.renderer.failing = false
        button("Yeniden dene").performClick()

        compose.onNodeWithContentDescription("Sayfa 1 / 1").assertIsDisplayed()
    }

    @Test
    fun brokenImageSaysWhichQuestion() {
        val fixture = PaperFixture()
        fixture.maker.error = PaperImageException("2", File("soru.png"))

        show(fixture, "preview-broken-question")

        button("2. sorunun (Üçgenler) görseli açılamadı. Bu soruyu çıkarıp yeniden dene.").assertIsDisplayed()
    }

    @Test
    fun brokenLogoIsSaid() {
        val fixture = PaperFixture()
        fixture.maker.error = PaperImageException(null, File("logo.png"))

        show(fixture)

        button("Logo görseli açılamadı. Kâğıt ayarlarından logoyu değiştir ya da kaldır.").assertIsDisplayed()
    }

    @Test
    fun lowQualityNoticeCountsQuestions() {
        val soft = listOf("1" to "Olasılık", "2" to "Üçgenler").map { (id, topic) -> paperQuestion(id, topic, lowQuality = true) }
        val questions = FakeQuestions(soft)
        show(PaperFixture(questions = questions), "preview-low-quality")

        button("2 soru baskıda yumuşak çıkabilir").assertIsDisplayed()
    }

    @Test
    fun shrunkQuestionsAreCountedInASecondNotice() {
        val questions = FakeQuestions(listOf(paperQuestion("1", "Olasılık", lowQuality = true)))
        val fixture = PaperFixture(questions = questions)
        fixture.maker.shrunkCount = 2
        show(fixture, "preview-shrunk")

        button("1 soru baskıda yumuşak çıkabilir").assertIsDisplayed()
        button("2 soru sayfaya sığması için küçültüldü").assertIsDisplayed()
    }

    @Test
    fun noShrinkNoNotice() {
        show(PaperFixture())

        compose.onNodeWithText("küçültüldü", substring = true).assertDoesNotExist()
    }

    @Test
    fun nothingToPreview() {
        show(PaperFixture(queued = emptyList()), "preview-empty")

        button("Önizlenecek soru yok").assertIsDisplayed()
        button("Yazdır").assertIsNotEnabled()
    }

    @Test
    fun largeFontKeepsButtonsReachable() {
        show(PaperFixture(), "preview-large-font") { LargeFont(it) }

        button("Görsel").performScrollTo().assertIsDisplayed()
        button("WhatsApp’la gönder").performScrollTo().assertIsDisplayed()
        compose.onNode(hasContentDescription("Sayfa 1 / 3")).assertIsDisplayed()
    }

    @Test
    fun landscapePutsPanelBesideThePage() {
        show(PaperFixture(), "preview-landscape") { Landscape(it) }

        button("Görsel").performScrollTo().assertIsDisplayed()
        page(1).assertIsDisplayed()
    }
}
