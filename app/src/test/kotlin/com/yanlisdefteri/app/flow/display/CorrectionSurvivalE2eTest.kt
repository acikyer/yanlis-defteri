package com.yanlisdefteri.app.flow.display

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.flow.correction.CorrectionFlow
import com.yanlisdefteri.app.flow.see
import com.yanlisdefteri.app.flow.tap
import com.yanlisdefteri.app.flow.tapDescription
import com.yanlisdefteri.app.flow.waitFor
import com.yanlisdefteri.app.testing.samples.SamplePage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** AKIS-29: döndürme açısı ve kırpma çerçeveleri gerçek işlenmiş fotoğrafta korunur. */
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

    @Test
    fun cropFrames() {
        val count = openFirstQuestion()
        robot.tap("Kırp")
        robot.waitFor(hasContentDescription("1. çerçeve"))
        robot.tap("Çerçeve ekle")

        survives { robot.see("${count + 1} soruyu ayrı ayrı kes") }
    }
}
