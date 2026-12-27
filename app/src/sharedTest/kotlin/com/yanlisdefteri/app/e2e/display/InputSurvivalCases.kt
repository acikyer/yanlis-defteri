package com.yanlisdefteri.app.e2e.display

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.material3.R as MaterialR
import com.yanlisdefteri.app.e2e.DatePickerDriver
import com.yanlisdefteri.app.e2e.SEARCH_HINT
import com.yanlisdefteri.app.e2e.paper.PaperE2eTest
import com.yanlisdefteri.app.integration.FakeAndroidKeyStore
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SampleReview
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.ui.notebook.formatDay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

private const val BOOK_HINT = "Kitap adı yaz"
private const val TYPED = "Yeni Deneme Kitabı"
private const val DUE_AGE_DAYS = 10L
private const val TEST_HINT = "Test adı ya da numarası yaz"
private const val TYPED_KEY = "denenen-anahtar"
private const val PICKED_HOUR = 21

/** AKIS-29: her girdi yatay, koyu tema ve %200 yazıda, bir de geri alınınca aranır. */
@Suppress("TooManyFunctions")
abstract class InputSurvivalCases : PaperE2eTest() {
    @get:Rule(order = -1)
    val keyStore = FakeAndroidKeyStore()

    protected abstract val display: DisplayChanger

    private fun survives(assertKept: () -> Unit) {
        assertKept()
        DisplayChange.entries.forEach { change ->
            display.apply(change)
            recreate()
            kept("$change uygulanınca", assertKept)
            display.revert(change)
            recreate()
            kept("$change geri alınınca", assertKept)
        }
    }

    private fun kept(
        step: String,
        assertKept: () -> Unit,
    ) {
        runCatching(assertKept).onFailure { throw AssertionError("$step girdi kayboldu: ${it.message}", it) }
    }

    private fun chip(text: String) = compose.onNode(hasText(text) and isSelectable())

    private fun choose(text: String) {
        waitText(text)
        chip(text).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun assertChosen(text: String) {
        waitText(text)
        chip(text).performScrollTo().assertIsSelected()
    }

    private fun type(
        matcher: SemanticsMatcher,
        value: String,
    ) {
        waitUntil { exists(matcher) }
        compose.onNode(matcher).performTextReplacement(value)
        compose.waitForIdle()
    }

    private fun assertTyped(value: String) {
        val field = hasSetTextAction() and hasText(value)
        waitUntil { exists(field) }
        compose.onNode(field).assertExists()
    }

    private fun openQuestion() {
        launchNotebook()
        click("Sık liste")
        revealText(name(app.entries.first()))
        click(name(app.entries.first()))
    }

    private fun openBulk() {
        launchNotebook()
        click("Sık liste")
        select(app.entries[0])
        select(app.entries[1])
    }

    @Test
    @Covers("AKIS-29")
    fun searchQuery() {
        launchNotebook()
        tap("Ara")
        waitText(SEARCH_HINT)
        type(hasSetTextAction(), "üslü")

        survives { assertTyped("üslü") }
    }

    @Test
    @Covers("AKIS-29")
    fun filterChoices() {
        launchNotebook()
        tap("Süz")
        choose("Fen")
        choose("Dikkatsizlik")

        survives {
            assertChosen("Fen")
            assertChosen("Dikkatsizlik")
        }
    }

    @Test
    @Covers("AKIS-29")
    fun notebookSelection() {
        openBulk()

        survives { waitText("2 soru seçili") }
    }

    @Test
    @Covers("AKIS-29")
    fun bulkTaggingChoices() {
        openBulk()
        click("Etiketle")
        choose("Fen")
        choose("Dikkatsizlik")

        survives {
            waitText("2 soruyu etiketle")
            assertChosen("Fen")
            assertChosen("Dikkatsizlik")
        }
    }

    @Test
    @Covers("AKIS-29")
    fun bulkBookPickerTypedName() {
        openBulk()
        click("Etiketle")
        scrollClick("Kitap")
        waitText(BOOK_HINT)
        type(hasSetTextAction(), TYPED)

        survives { assertTyped(TYPED) }
    }

    @Test
    @Covers("AKIS-29")
    fun bulkTestPickerTypedName() {
        openBulk()
        click("Etiketle")
        scrollClick("Test")
        waitText(TEST_HINT)
        type(hasSetTextAction(), "12A")

        survives { assertTyped("12A") }
    }

    @Test
    @Covers("AKIS-29")
    fun questionTestNameAndNumber() {
        openQuestion()
        scrollClick("Kitap")
        waitText("Kitap ve test")
        type(hasSetTextAction() and hasText("Test"), "12A")
        type(hasSetTextAction() and hasText("Soru no"), "147")

        survives {
            assertTyped("12A")
            assertTyped("147")
        }
    }

    @Test
    @Covers("AKIS-29")
    fun questionInfoReason() {
        openQuestion()
        choose("Süre")

        survives { assertChosen("Süre") }
    }

    @Test
    @Covers("AKIS-29")
    fun questionBookPickerTypedName() {
        openQuestion()
        scrollClick("Kitap")
        waitText("Kitap ve test")
        waitUntil { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(hasSetTextAction())[0].performTextReplacement(TYPED)
        compose.waitForIdle()

        survives { assertTyped(TYPED) }
    }

    @Test
    @Covers("AKIS-29")
    fun settingsConnection() {
        launchHome()
        tap("Ayarlar")
        type(hasSetTextAction() and hasText("API adresi"), "https://ornek.test/v1")
        type(hasSetTextAction() and hasText("Model"), "ornek-model")

        survives {
            assertTyped("https://ornek.test/v1")
            assertTyped("ornek-model")
        }
    }

    @Test
    @Covers("AKIS-29")
    fun reviewGoalDraft() {
        launchHome()
        tap("Ayarlar")
        scrollClick("Tekrar hedefi")
        waitText("Günde")
        val before = goalTexts()
        tap("Artır")
        waitUntil { goalTexts() != before }
        val chosen = goalTexts()

        survives { waitUntil { goalTexts() == chosen } }
    }

    /** Kaydedilmeyen anahtar ViewModel'de durur; kayıtlı anahtar alana geri yüklenmez (savedKeyIsNeverLoadedIntoTheField). */
    @Test
    @Covers("AKIS-29")
    fun settingsTypedApiKey() {
        launchHome()
        tap("Ayarlar")
        type(hasSetTextAction() and hasText("API anahtarı"), TYPED_KEY)
        val typed = SemanticsMatcher("yazılan anahtar") { it.config.getOrNull(SemanticsProperties.InputText)?.text == TYPED_KEY }

        survives { waitUntil { exists(typed) } }
    }

    @Test
    @Covers("AKIS-29")
    fun reviewGoalOpenTimeDialog() {
        launchHome()
        tap("Ayarlar")
        scrollClick("Tekrar hedefi")
        scrollClick("Saat")
        waitText("Tamam")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val hour = context.getString(MaterialR.string.m3c_time_picker_hour_24h_suffix, PICKED_HOUR)
        waitUntil { exists(hasContentDescription(hour)) }
        compose.onNodeWithContentDescription(hour).performClick()
        compose.waitForIdle()

        survives {
            waitText("Tamam")
            compose.onNodeWithText("Vazgeç").performScrollTo().assertIsDisplayed()
        }
        scrollClick("Tamam")
        waitText(LocalTime.of(PICKED_HOUR, 0).format(DateTimeFormatter.ofPattern("HH.mm")))
    }

    private fun goalTexts(): List<String> = texts(" soru")

    private fun texts(part: String): List<String> =
        compose
            .onAllNodes(hasText(part, substring = true))
            .fetchSemanticsNodes()
            .map { it.config.toString().substringAfter("Text : ").substringBefore(']') }

    @Test
    @Covers("AKIS-29")
    fun examSetupSubject() {
        launchHome()
        scrollClick("Süreli deneme")
        waitText("Defterde 3 var")
        choose("Fen")

        survives {
            assertChosen("Fen")
            waitText("Defterde 1 var")
        }
    }

    @Test
    @Covers("AKIS-29")
    fun runningExamPosition() {
        launchHome()
        scrollClick("Süreli deneme")
        click("Denemeyi başlat")
        waitText("Soru 1")
        click("Sonraki soru")
        waitText("Soru 2")

        survives { waitText("Soru 2") }
    }

    @Test
    @Covers("AKIS-29")
    fun examMarks() {
        launchHome()
        scrollClick("Süreli deneme")
        click("Denemeyi başlat")
        click("Bitir")
        click("Denemeyi bitir")
        tap("1. soru çözdüm")
        val mark = hasContentDescription("1. soru çözdüm") and isSelected()
        waitUntil { exists(mark) }

        survives { waitUntil { exists(mark) } }
    }

    @Test
    @Covers("AKIS-29")
    fun a4Draft() {
        openPaper(app.entries.take(3))
        row("çıkar", app.entries[1]).performScrollTo().performClick()
        waitText("2 soru seçili")
        val order = rowNames()

        survives {
            waitText("2 soru seçili")
            waitUntil { rowNames() == order }
        }
    }

    @Test
    @Covers("AKIS-29")
    fun dateRangeChoice() {
        launchNotebook()
        tap("Süz")
        scrollClick("Tarih seç")
        waitText("Eklenme tarihi")
        val days = DatePickerDriver(compose)
        days.click(app.today.minusDays(1))
        days.click(app.today)
        click("Uygula")
        waitGone("Eklenme tarihi")
        val range = "${formatDay(app.today.minusDays(1), app.today)} ile ${formatDay(app.today, app.today)} arası"
        waitText(range)

        survives { waitText(range) }
    }

    @Test
    @Covers("AKIS-29")
    fun paperSettingsDraft() {
        openPaper()
        openSettings()
        typeTitle("Hafta sonu tekrarı")
        val option = hasText("Ad soyad alanı") and isToggleable()
        compose.onNode(option).performScrollTo().performClick()
        compose.waitForIdle()
        val wasOn = runCatching { compose.onNode(option).assertIsOn() }.isSuccess

        survives {
            waitText("Tarih")
            assertTyped("Hafta sonu tekrarı")
            compose.onNode(option).performScrollTo().assert(if (wasOn) isOn() else isOff())
        }
    }

    @Test
    @Covers("AKIS-29")
    fun lessonPageChoice() {
        openQuestion()
        scrollClick("Ders")
        waitText("Tamam")
        choose("Fen Bilimleri")

        survives { assertChosen("Fen Bilimleri") }
    }

    @Test
    @Covers("AKIS-29")
    fun newBookDialogTypedName() {
        openQuestion()
        scrollClick("Kitap")
        waitText("Kitap ve test")
        scrollClick("Yeni kitap ekle")
        type(hasSetTextAction() and hasText("Kitap adı"), TYPED)

        survives { assertTyped(TYPED) }
    }

    @Test
    @Covers("AKIS-29")
    fun examSetupDuration() {
        launchHome()
        scrollClick("Süreli deneme")
        waitText("Defterde 3 var")
        val before = texts(" dk")
        compose.onAllNodes(hasContentDescription("Artır"))[1].performScrollTo().performClick()
        waitUntil { texts(" dk") != before }
        val chosen = texts(" dk")

        survives { waitUntil { texts(" dk") == chosen } }
    }

    @Test
    @Covers("AKIS-29")
    fun previewGreyChoice() {
        openPaper()
        click("Önizle")
        waitText("Gri baskı")
        val grey = hasText("Gri baskı") and isToggleable()
        compose.onNode(grey).performClick()
        compose.waitForIdle()

        survives {
            waitUntil { exists(grey) }
            compose.onNode(grey).assertIsOn()
        }
    }

    @Test
    @Covers("AKIS-29")
    fun cardModePosition() {
        val due = SampleReview(0, 0, app.today.minusDays(1), learned = false)
        val cards = app.samples(Seed.SMALL).take(2).map { it.copy(addedOn = app.today.minusDays(DUE_AGE_DAYS), review = due) }
        runBlocking { app.reset(cards) }
        launchHome()
        scrollClick("Bugün tekrar edilecek")
        waitText("1 / 2")
        click("Çözdüm")
        waitText("2 / 2")

        survives { waitText("2 / 2") }
    }
}
