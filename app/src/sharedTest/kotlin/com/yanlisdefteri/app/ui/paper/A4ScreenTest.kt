package com.yanlisdefteri.app.ui.paper

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.paper.PaperScale
import com.yanlisdefteri.app.paper.PaperTemplate
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.FakeQuestions
import com.yanlisdefteri.app.testing.Landscape
import com.yanlisdefteri.app.testing.LargeFont
import com.yanlisdefteri.app.testing.PaperFixture
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.question
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@Suppress("TooManyFunctions") // Her test bir düğme ya da durumdur.
@RunWith(AndroidJUnit4::class)
class A4ScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val opened = mutableListOf<String>()

    private fun show(
        fixture: PaperFixture,
        name: String = "a4",
        wrapper: @Composable (@Composable () -> Unit) -> Unit = { it() },
    ) {
        compose.captureScreen(name) {
            wrapper {
                A4Destination(
                    dependencies = fixture.dependencies,
                    routeIds = emptyList(),
                    onAddQuestions = { opened += "add" },
                    onOpenSettings = { opened += "settings" },
                    onOpenPreview = { opened += "preview" },
                )
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasContentDescription("Sorular yükleniyor")).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun node(description: String) = compose.onNodeWithContentDescription(description)

    private fun SemanticsNodeInteraction.runAction(label: String) {
        val actions = fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnUiThread { actions.first { it.label == label }.action() }
        compose.waitForIdle()
    }

    private fun SemanticsNodeInteraction.actionLabels() =
        fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.CustomActions)
            .orEmpty()
            .map { it.label }

    @Test
    fun listShowsQueuedQuestionsWithNumbersAndSizes() {
        show(PaperFixture())

        compose.onNode(isHeading() and hasText("A4 hazırla")).assertIsDisplayed()
        compose.onNodeWithText("3 soru seçili").assertIsDisplayed()
        listOf("1", "2", "3", "Olasılık", "Üçgenler", "Özdeşlikler").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText("Önizle").assertIsEnabled()
    }

    @Test
    @Covers("KAG-01", "KAG-05", "KAG-10")
    fun headerAndBottomButtonsReportTheirTarget() {
        show(PaperFixture())

        node("Başlık, tarih ve logo").performClick()
        compose.onNodeWithText("Soru ekle").performClick()
        compose.onNodeWithText("Önizle").performClick()

        assertEquals(listOf("settings", "add", "preview"), opened)
    }

    @Test
    @Covers("KAG-02", "KAG-03", "KAG-04")
    fun templateCardsSelectExactlyOneAndPersist() {
        val fixture = PaperFixture()
        show(fixture)
        compose.onNodeWithText("İki sütun").assertIsSelected()

        compose.onNodeWithText("Çözüm boşluklu").performClick()
        compose.onNodeWithText("Çözüm boşluklu").assertIsSelected()
        compose.onNodeWithText("İki sütun").assertIsNotSelected()
        assertEquals(PaperTemplate.SOLUTION_SPACE, fixture.store.settings.value.template)

        compose.onNodeWithText("Kesilebilir").performClick()
        assertEquals(PaperTemplate.CUT_CARDS, fixture.store.settings.value.template)
        compose.onNodeWithText("İki sütun").performClick()
        assertEquals(PaperTemplate.TWO_COLUMNS, fixture.store.settings.value.template)
    }

    @Test
    @Covers("KAG-06")
    fun sizeButtonCyclesNormalLargeSmall() {
        val fixture = PaperFixture()
        show(fixture)
        val button = node("Olasılık, boyutu değiştir")

        listOf(PaperScale.LARGE to "Büyük", PaperScale.SMALL to "Küçük", PaperScale.NORMAL to "Normal").forEach { (scale, text) ->
            button.performClick()
            compose.waitForIdle()
            assertEquals(
                scale,
                fixture.draft.entries.value
                    .first()
                    .scale,
            )
            assertEquals(text, button.fetchSemanticsNode().config[SemanticsProperties.StateDescription])
        }
    }

    @Test
    @Covers("KAG-07")
    fun draggingTheHandleReordersAndRenumbers() {
        val fixture = PaperFixture()
        show(fixture)

        node("Olasılık, sürükle").performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(0f, height / 6f)) }
            repeat(20) { moveBy(Offset(0f, height / 6f)) }
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf(2L, 3L, 1L), fixture.queuedIds())

        node("Olasılık, sürükle").performTouchInput {
            down(center)
            repeat(40) { moveBy(Offset(0f, -height / 6f)) }
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf(1L, 2L, 3L), fixture.queuedIds())
    }

    @Test
    fun dragNearTheEdgeScrollsThroughALongList() {
        val questions = FakeQuestions((1L..12L).map { question(it, "Konu $it") })
        val fixture = PaperFixture(queued = (1L..12L).toList(), questions = questions)
        show(fixture, "a4-long")
        val handle = node("Konu 1, sürükle")
        handle.performScrollTo()

        handle.performTouchInput {
            down(center)
            repeat(30) { moveBy(Offset(0f, height / 3f)) }
        }
        compose.mainClock.advanceTimeBy(3_000)
        handle.performTouchInput { up() }
        compose.waitForIdle()

        assertEquals(11, fixture.queuedIds().indexOf(1L))
    }

    @Test
    fun cancelledDragKeepsTheOrder() {
        val fixture = PaperFixture()
        show(fixture)

        node("Olasılık, sürükle").performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(0f, height / 4f)) }
            cancel()
        }

        assertEquals(listOf(1L, 2L, 3L), fixture.queuedIds())
    }

    @Test
    fun accessibilityActionsMoveOnlyWherePossible() {
        val fixture = PaperFixture()
        show(fixture)
        assertEquals(listOf("Aşağı taşı"), node("Olasılık, sürükle").actionLabels())
        assertEquals(listOf("Yukarı taşı", "Aşağı taşı"), node("Üçgenler, sürükle").actionLabels())
        assertEquals(listOf("Yukarı taşı"), node("Özdeşlikler, sürükle").actionLabels())

        node("Olasılık, sürükle").runAction("Aşağı taşı")
        assertEquals(listOf(2L, 1L, 3L), fixture.queuedIds())
        node("Özdeşlikler, sürükle").runAction("Yukarı taşı")
        assertEquals(listOf(2L, 3L, 1L), fixture.queuedIds())
    }

    @Test
    @Covers("KAG-08", "KAG-10")
    fun removingEveryQuestionShowsEmptyStateAndDisablesPreview() {
        val fixture = PaperFixture()
        show(fixture)

        node("Olasılık, çıkar").performClick()
        assertEquals(listOf(2L, 3L), fixture.queuedIds())
        compose.onNodeWithText("2 soru seçili").assertIsDisplayed()
        node("Üçgenler, çıkar").performClick()
        node("Özdeşlikler, çıkar").performClick()

        compose.onNodeWithText("Kâğıtta soru yok").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Önizle").assertIsNotEnabled()
    }

    @Test
    fun sameTopicQuestionsAreTellable() {
        val questions = FakeQuestions(listOf(question(1, "Olasılık"), question(2, "Olasılık"), question(3, null, "Türkçe")))
        val fixture = PaperFixture(questions = questions)
        show(fixture)

        node("Olasılık, 2. soru, çıkar").performClick()

        assertEquals(listOf(1L, 3L), fixture.queuedIds())
        node("Türkçe, boyutu değiştir").assertIsDisplayed()
    }

    @Test
    @Covers("KAG-09")
    fun qrCheckboxToggles() {
        val fixture = PaperFixture()
        show(fixture)
        val box = compose.onNodeWithText("Karekod ekle")

        box.performScrollTo().assertIsOn().performClick()
        box.assertIsOff()
        assertFalse(fixture.store.settings.value.showQrCode)
        box.performClick().assertIsOn()
        assertTrue(fixture.store.settings.value.showQrCode)
    }

    @Test
    fun loadFailureOffersRetry() {
        val fixture = PaperFixture()
        fixture.questions.failing = true
        show(fixture)
        compose.onNodeWithText("Sorular okunamadı.").performScrollTo().assertIsDisplayed()

        fixture.questions.failing = false
        compose.onNodeWithText("Yeniden dene").performScrollTo().performClick()

        compose.onNodeWithText("Olasılık").assertIsDisplayed()
        assertEquals(listOf(1L, 2L, 3L), fixture.queuedIds())
    }

    @Test
    fun failedSettingWriteIsSaid() {
        val fixture = PaperFixture()
        show(fixture)
        fixture.store.failing = true

        compose.onNodeWithText("Kesilebilir").performClick()

        compose.onNodeWithText("Değişiklik kaydedilemedi.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun largeFontKeepsEveryControlReachable() {
        val fixture = PaperFixture()
        show(fixture, "a4-large-font") { LargeFont(it) }

        node("Olasılık, çıkar").performScrollTo().assertIsDisplayed()
        node("Özdeşlikler, boyutu değiştir").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Karekod ekle").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Önizle").assertIsDisplayed()
    }

    @Test
    fun landscapeScrollsToTheList() {
        show(PaperFixture(), "a4-landscape") { Landscape(it) }

        node("Özdeşlikler, sürükle").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Önizle").assertIsDisplayed()
    }

    @Test
    fun emptyPaperScreenshot() {
        show(PaperFixture(queued = emptyList()), "a4-empty")

        compose.onNodeWithText("0 soru seçili").assertIsDisplayed()
        compose.onNodeWithText("Önizle").assertIsNotEnabled()
    }
}
