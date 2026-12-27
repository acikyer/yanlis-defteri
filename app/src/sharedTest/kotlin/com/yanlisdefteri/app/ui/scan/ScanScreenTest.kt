package com.yanlisdefteri.app.ui.scan

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.scan.ScanNotice
import com.yanlisdefteri.app.scan.ScanState
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.ui.notebook.SynchronousImages
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScanScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val recorded = RecordedActions()
    private var state by mutableStateOf<ScanState>(ScanState.Searching())
    private var camera by mutableStateOf(CameraStatus.READY)
    private var torchOn by mutableStateOf<Boolean?>(false)

    private fun show() {
        compose.setContent {
            YanlisDefteriTheme { SynchronousImages { TestScanScreen(state, camera, torchOn, recorded.actions) } }
        }
    }

    @Test
    @Covers("KRK-01", "KRK-02")
    fun closeAndTorchReportTapsAndTorchStateIsRead() {
        show()

        compose.onNodeWithText("Karekod oku").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        compose.onNodeWithContentDescription("Kapat").performClick()
        compose.onNodeWithContentDescription("Flaş").assertIsOff().assert(hasState("Kapalı")).performClick()
        compose.runOnUiThread { torchOn = true }
        compose.onNodeWithContentDescription("Flaş").assertIsOn().assert(hasState("Açık"))

        assertEquals(listOf("close", "torch"), recorded.events)
    }

    @Test
    fun withoutFlashOnlyCloseIsClickable() {
        torchOn = null
        show()

        compose.onNodeWithContentDescription("Flaş").assertDoesNotExist()
        compose.onAllNodes(hasClickAction()).assertCountEquals(1)
    }

    @Test
    fun searchingShowsHintAndEveryNotice() {
        show()
        val messages =
            mapOf(
                null to "Karekodu kameraya gösterin",
                ScanNotice.FOREIGN_CODE to "Bu karekod bu uygulamaya ait değil",
                ScanNotice.MISSING_QUESTION to "Bu soru bu telefonda kayıtlı değil",
                ScanNotice.LOOKUP_FAILED to "Soru açılamadı. Karekodu yeniden gösterin.",
                ScanNotice.SOLVED to "Çözüldü olarak kaydedildi",
                ScanNotice.UNSOLVED to "Çözülemedi olarak kaydedildi",
            )

        for ((notice, message) in messages) {
            compose.runOnUiThread { state = ScanState.Searching(notice) }
            compose.onNodeWithText(message).assertIsDisplayed()
        }
        compose.onNodeWithTag(MARKERS_TAG).assertDoesNotExist()
    }

    @Test
    @Covers("KRK-03", "KRK-04", "KRK-05")
    fun foundQuestionShowsDetailsAndReportsEveryButton() {
        state = ScanState.Found(sampleQuestion())
        show()

        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTag(THUMBNAIL_TAG), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(MARKERS_TAG).assertIsDisplayed()
        compose.onNodeWithText("Matematik soru bankası, 25 Aralık").assertIsDisplayed()
        compose.onNodeWithText("Olasılık").performClick()
        compose.onNodeWithText("Çözülemedi").performClick()
        compose.onNodeWithText("Çözüldü").performClick()

        assertEquals(listOf("open 7", "answer false", "answer true"), recorded.events)
    }

    @Test
    fun savingDisablesAnswersAndFailureKeepsQuestion() {
        state = ScanState.Found(sampleQuestion(), saving = true)
        show()

        compose.onNodeWithText("Kaydediliyor…").assertIsDisplayed()
        compose.onNodeWithText("Çözüldü").assertIsNotEnabled()
        compose.onNodeWithText("Çözülemedi").assertIsNotEnabled()
        compose.onNodeWithText("Olasılık").assertIsNotEnabled()

        compose.runOnUiThread { state = ScanState.Found(sampleQuestion(), saveFailed = true) }
        compose.onNodeWithText("Kaydedilemedi. Yeniden deneyin.").assertIsDisplayed()
        compose.onNodeWithText("Olasılık").assertIsDisplayed()
        compose.onNodeWithText("Çözüldü").performClick()

        assertEquals(listOf("answer true"), recorded.events)
    }

    @Test
    @Covers("KRK-07", "KRK-08")
    fun cameraProblemsExplainAndOfferOnlyWorkingButtons() {
        show()

        compose.runOnUiThread { camera = CameraStatus.DENIED }
        compose.onNodeWithText("Karekodu okumak için kameraya izin verin.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Flaş").assertDoesNotExist()
        compose.onNodeWithText("İzin ver").performClick()
        compose.runOnUiThread { camera = CameraStatus.BLOCKED }
        compose.onNodeWithText("Ayarları aç").performClick()
        compose.runOnUiThread { camera = CameraStatus.NO_CAMERA }
        compose.onNodeWithText("Kamera yok").assertIsDisplayed()
        compose.onAllNodes(hasClickAction()).assertCountEquals(1)
        compose.runOnUiThread { camera = CameraStatus.FAILED }
        compose.onNodeWithText("Kamera açılamadı").assertIsDisplayed()
        compose.onNodeWithText("Yeniden dene").performClick()
        compose.runOnUiThread { camera = CameraStatus.REQUESTING }
        compose.onAllNodes(hasClickAction()).assertCountEquals(1)

        assertEquals(listOf("permission", "settings", "retry"), recorded.events)
    }

    @Test
    @Covers("KRK-06")
    fun foundQuestionCanBeLeftWithoutAnAnswer() {
        state = ScanState.Found(sampleQuestion())
        show()

        compose.onNodeWithContentDescription("Vazgeç").performClick()
        compose.runOnUiThread { state = ScanState.Found(sampleQuestion(), saving = true) }
        compose.onNodeWithContentDescription("Vazgeç").assertIsNotEnabled()

        assertEquals(listOf("dismiss"), recorded.events)
    }

    private fun hasState(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    private fun hasTag(tag: String) = SemanticsMatcher.expectValue(SemanticsProperties.TestTag, tag)
}
