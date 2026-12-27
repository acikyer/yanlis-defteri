package com.yanlisdefteri.app.ui.paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.FakeQuestions
import com.yanlisdefteri.app.testing.Landscape
import com.yanlisdefteri.app.testing.LargeFont
import com.yanlisdefteri.app.testing.Narrow
import com.yanlisdefteri.app.testing.PaperFixture
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.paperQuestion
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.sheet.QuestionSize
import com.yanlisdefteri.core.sheet.SheetLayout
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
                    arrivalId = "test",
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
    fun unreadableSettingsOfferRetryAndBlockPreview() {
        val fixture = PaperFixture()
        val store = BrokenSettingsStore(fixture.store)
        compose.captureScreen("a4-settings-failed-large-font") {
            LargeFont {
                A4Destination(
                    dependencies = fixture.dependencies.copy(settingsStore = store),
                    routeIds = emptyList(),
                    arrivalId = "test",
                    onAddQuestions = {},
                    onOpenSettings = {},
                    onOpenPreview = {},
                )
            }
        }
        compose.onNodeWithText("Ayarlar okunamadı.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Önizle").assertIsNotEnabled()

        store.failing = false
        compose.onNodeWithText("Yeniden dene").performScrollTo().performClick()

        compose.onNodeWithText("Ayarlar okunamadı.").assertDoesNotExist()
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
        assertEquals(SheetLayout.SOLUTION_SPACE, fixture.store.settings.value.layout)

        compose.onNodeWithText("Kesilebilir").performClick()
        assertEquals(SheetLayout.CUTOUT, fixture.store.settings.value.layout)
        compose.onNodeWithText("İki sütun").performClick()
        assertEquals(SheetLayout.TWO_COLUMN, fixture.store.settings.value.layout)
    }

    @Test
    @Covers("KAG-06")
    fun sizeButtonCyclesNormalLargeSmall() {
        val fixture = PaperFixture()
        show(fixture)
        val button = node("Olasılık, boyutu değiştir")

        listOf(QuestionSize.LARGE, QuestionSize.SMALL, QuestionSize.NORMAL).forEach { scale ->
            val text = scale.displayName
            button.performClick()
            compose.waitForIdle()
            assertEquals(
                scale,
                fixture.draft.entries.value
                    .first()
                    .size,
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
        assertEquals(listOf("2", "3", "1"), fixture.queuedIds())

        node("Olasılık, sürükle").performTouchInput {
            down(center)
            repeat(40) { moveBy(Offset(0f, -height / 6f)) }
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf("1", "2", "3"), fixture.queuedIds())
    }

    @Test
    fun rowsOfDifferentHeightsKeepTheirOwnDragDistance() {
        val names = listOf("Olasılık", "Sürdürülebilir Kalkınma", "Üçgenler")
        val questions = names.mapIndexed { index, name -> paperQuestion("${index + 1}", name) }
        val fixture = PaperFixture(questions = FakeQuestions(questions))
        show(fixture)

        dragBy("Olasılık", 80.dp)
        assertEquals(listOf("2", "1", "3"), fixture.queuedIds())
        dragBy("Sürdürülebilir Kalkınma", 48.dp)
        assertEquals(listOf("1", "2", "3"), fixture.queuedIds())
    }

    private fun dragBy(
        name: String,
        distance: Dp,
    ) {
        node("$name, sürükle").performTouchInput {
            down(center)
            moveBy(Offset(0f, viewConfiguration.touchSlop + 1f))
            repeat(8) { moveBy(Offset(0f, distance.toPx() / 8)) }
            up()
        }
        compose.waitForIdle()
    }

    @Test
    fun dragNearTheEdgeScrollsThroughALongList() {
        val questions = FakeQuestions((1..12).map { paperQuestion("$it", "Konu $it") })
        val fixture = PaperFixture(queued = (1..12).map { "$it" }, questions = questions)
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

        assertEquals(11, fixture.queuedIds().indexOf("1"))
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

        assertEquals(listOf("1", "2", "3"), fixture.queuedIds())
    }

    @Test
    fun accessibilityActionsMoveOnlyWherePossible() {
        val fixture = PaperFixture()
        show(fixture)
        assertEquals(listOf("Aşağı taşı"), node("Olasılık, sürükle").actionLabels())
        assertEquals(listOf("Yukarı taşı", "Aşağı taşı"), node("Üçgenler, sürükle").actionLabels())
        assertEquals(listOf("Yukarı taşı"), node("Özdeşlikler, sürükle").actionLabels())

        node("Olasılık, sürükle").runAction("Aşağı taşı")
        assertEquals(listOf("2", "1", "3"), fixture.queuedIds())
        node("Özdeşlikler, sürükle").runAction("Yukarı taşı")
        assertEquals(listOf("2", "3", "1"), fixture.queuedIds())
    }

    @Test
    @Covers("KAG-08", "KAG-10")
    fun removingEveryQuestionShowsEmptyStateAndDisablesPreview() {
        val fixture = PaperFixture()
        show(fixture)

        node("Olasılık, çıkar").performClick()
        assertEquals(listOf("2", "3"), fixture.queuedIds())
        compose.onNodeWithText("2 soru seçili").assertIsDisplayed()
        node("Üçgenler, çıkar").performClick()
        node("Özdeşlikler, çıkar").performClick()

        compose.onNodeWithText("Kâğıtta soru yok").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Önizle").assertIsNotEnabled()
    }

    @Test
    fun sameTopicQuestionsAreTellable() {
        val repeated = listOf(paperQuestion("1", "Olasılık"), paperQuestion("2", "Olasılık"))
        val questions = FakeQuestions(repeated + paperQuestion("3", null, Subject.TURKISH))
        val fixture = PaperFixture(questions = questions)
        show(fixture)

        node("Olasılık, 2. soru, çıkar").performClick()

        assertEquals(listOf("1", "3"), fixture.queuedIds())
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
    @Covers("KAG-11")
    fun loadFailureOffersRetry() {
        val fixture = PaperFixture()
        fixture.questions.failing = true
        show(fixture)
        compose.onNodeWithText("Sorular okunamadı.").performScrollTo().assertIsDisplayed()

        fixture.questions.failing = false
        compose.onNodeWithText("Yeniden dene").performScrollTo().performClick()

        compose.onNodeWithText("Olasılık").assertIsDisplayed()
        assertEquals(listOf("1", "2", "3"), fixture.queuedIds())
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
    fun narrowScreenKeepsNamesReadableAndControlsLargeEnough() {
        show(PaperFixture(), "a4-narrow") { Narrow(it) }

        assertRowsFit()
    }

    @Test
    fun narrowScreenWithLargeFontKeepsControlsLargeEnough() {
        show(PaperFixture(), "a4-narrow-large-font") { Narrow { LargeFont(it) } }

        assertRowsFit()
    }

    @Test
    fun slightlyLargerFontKeepsNamesOnOneLine() {
        show(PaperFixture()) { DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(1.3f), it) }

        assertRowsFit()
    }

    @Test
    fun ordinaryScreenKeepsControlsLargeEnough() {
        show(PaperFixture())

        assertRowsFit()
    }

    @Test
    fun longTopicNamesBreakOnlyBetweenWords() {
        val names = listOf("Sürdürülebilir Kalkınma", "Modifikasyon ve Adaptasyon", "Biyoteknoloji", "Özdeşlikler")
        val ids = names.indices.map { "${it + 1}" }
        var width by mutableIntStateOf(360)
        val fixture = PaperFixture(ids, FakeQuestions(ids.zip(names) { id, name -> paperQuestion(id, name) }))
        show(fixture, "a4-long-names") {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, 800.dp)), it)
        }

        listOf(360, 372, 384, 390, 393, 411).forEach { next ->
            compose.runOnUiThread { width = next }
            names.forEach { name ->
                val layout = nameLayout(name)
                for (line in 0 until layout.lineCount - 1) {
                    assertEquals("$name, $next dp", ' ', name[layout.getLineEnd(line) - 1])
                }
            }
        }
    }

    private fun nameLayout(name: String): TextLayoutResult {
        val lines = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(name).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(lines)
        return lines.single()
    }

    private fun assertRowsFit() {
        listOf("Olasılık", "Üçgenler", "Özdeşlikler").forEach { name ->
            listOf("boyutu değiştir", "sürükle", "çıkar").forEach { control ->
                node("$name, $control")
                    .performScrollTo()
                    .assertIsDisplayed()
                    .assertAtLeast48Dp()
            }
            assertEquals(name, 1, nameLayout(name).lineCount)
        }
    }

    private fun SemanticsNodeInteraction.assertAtLeast48Dp() {
        val bounds = getUnclippedBoundsInRoot()
        // Pikselden dp'ye dönüş 47,99998 verebilir.
        val minimum = 47.99.dp
        assertTrue("$bounds", bounds.width >= minimum && bounds.height >= minimum)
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
