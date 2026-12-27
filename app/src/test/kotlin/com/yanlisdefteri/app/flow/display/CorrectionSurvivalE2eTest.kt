package com.yanlisdefteri.app.flow.display

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.flow.correction.CorrectionFlow
import com.yanlisdefteri.app.flow.see
import com.yanlisdefteri.app.flow.tap
import com.yanlisdefteri.app.flow.tapDescription
import com.yanlisdefteri.app.flow.waitFor
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SamplePage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** AKIS-29: döndürme açısı, araç ayarları ve kırpma çerçeveleri gerçek işlenmiş fotoğrafta korunur. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h640dp-port-notnight-xhdpi")
class CorrectionSurvivalE2eTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val flow by lazy { CorrectionFlow(compose) }
    private val robot get() = flow.robot

    @Before
    fun setUp() = flow.setUp()

    @After
    fun tearDown() = flow.tearDown()

    private fun openFirstQuestion(): Int {
        flow.seed(flow.sample(SamplePage.THREE_QUESTIONS))
        val count = flow.drafts().size
        flow.openResults()
        robot.see("$count soru hazır")
        robot.tapDescription("Soru 1, Konu yok")
        return count
    }

    private fun recreate() {
        checkNotNull(flow.scenario).recreate()
        compose.waitForIdle()
    }

    private fun survives(assertKept: () -> Unit) {
        val changes =
            listOf(
                "+w640dp-h360dp-land" to "+w360dp-h640dp-port",
                "+night" to "+notnight",
            )
        assertKept()
        changes.forEach { (apply, revert) ->
            listOf(apply, revert).forEach {
                RuntimeEnvironment.setQualifiers(it)
                recreate()
                assertKept()
            }
        }
        listOf(2.0f, 1.0f).forEach {
            RuntimeEnvironment.setFontScale(it)
            recreate()
            assertKept()
        }
    }

    // Açı, "Döndür" aracının durum yazısındadır.
    private val turnedTool = hasText("Döndür") and SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription)

    private fun turnedState() =
        compose
            .onNode(turnedTool)
            .fetchSemanticsNode()
            .config[SemanticsProperties.StateDescription]

    @Test
    @Covers("AKIS-29")
    fun rotationValue() {
        openFirstQuestion()
        robot.tap("Döndür")
        robot.tap("90° döndür")
        compose.waitForIdle()
        val turned = turnedState()

        // Yeniden kurulan ekranda araçlar önizlemeyle birlikte gelir.
        survives {
            robot.waitFor(turnedTool)
            assertEquals(turned, turnedState())
        }
    }

    private val anySlider =
        SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)

    private fun slider(tool: String): SemanticsMatcher = anySlider and hasContentDescription("$tool ayarı")

    private fun sliderValue(tool: String): Float {
        // Yatay ekranda araç sırası dikey kaydırmanın altında kalır; görünürlüğü EditAudit denetler.
        compose.onNode(hasText(tool) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        robot.waitFor(slider(tool))
        return compose
            .onNode(slider(tool))
            .fetchSemanticsNode()
            .config[SemanticsProperties.ProgressBarRangeInfo]
            .current
    }

    private fun slide(
        tool: String,
        value: Float,
    ): Float {
        val before = sliderValue(tool)
        compose.onNode(slider(tool)).performSemanticsAction(SemanticsActions.SetProgress) { it(value) }
        compose.waitForIdle()
        val after = sliderValue(tool)
        assertNotEquals("$tool sürgüsü oynamadı", before, after)
        return after
    }

    @Test
    @Covers("AKIS-29")
    fun unsavedToolSettings() {
        openFirstQuestion()
        val chosen = mapOf("Döndür" to 7f, "Gölge" to 3f, "Netlik" to 2f).mapValues { (tool, value) -> slide(tool, value) }

        survives {
            robot.waitFor(anySlider)
            chosen.forEach { (tool, value) -> assertEquals(tool, value, sliderValue(tool)) }
        }
    }

    // Kalem aracını seçmek silmeyi kendisi açar; kaydedilmeyen değer "kapalı"dır ve araçtan çıkmadan aranır.
    @Test
    @Covers("AKIS-29")
    fun unsavedPenChoice() {
        openFirstQuestion()
        robot.tap("Kalem izi")
        val erase = hasText("Renkli kalemi sil") and isToggleable()
        robot.waitFor(erase)
        compose.onNode(erase).assertIsOn()
        robot.tap("Renkli kalemi sil")
        compose.onNode(erase).assertIsOff()

        survives {
            robot.waitFor(erase)
            compose.onNode(erase).assertIsOff()
        }
    }

    @Test
    @Covers("AKIS-29")
    fun cropFrames() {
        val count = openFirstQuestion()
        robot.tap("Kırp")
        robot.waitFor(hasContentDescription("1. çerçeve"))
        robot.tap("Çerçeve ekle")

        survives { robot.see("${count + 1} soruyu ayrı ayrı kes") }
    }
}
