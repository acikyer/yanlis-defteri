package com.yanlisdefteri.app.e2e

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.verticalScrollAxisRange
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.app.ui.notebook.formatDay
import com.yanlisdefteri.app.ui.notebook.pickerMillis
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.Locale
import androidx.compose.material3.R as MaterialR

private val dateChipValues = setOf("Bu hafta", "Bu ay", "Hepsi")
private val filterFragments = setOf("SUZ-04", "SUZ-05", "SUZ-06")

/** Alt sayfa, tarih penceresi ve birleşik kartlar da listeyle denetlenir. */
@RunWith(AndroidJUnit4::class)
open class OverlayAuditE2eTest : AppE2eTest() {
    private val titles get() = app.entries.map(::name).toSet()

    private fun openDateDialog() {
        launchNotebook()
        tap("Süz")
        scrollClick("Tarih seç")
        waitText("Eklenme tarihi")
    }

    // Gün hücresinin adı Material'ın cihaz dilindeki biçimidir; bugünde "bugün" öneki de taşır.
    @OptIn(ExperimentalMaterial3Api::class)
    private fun dayNames(): Set<String> {
        val formatter = DatePickerDefaults.dateFormatter()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val today = context.getString(MaterialR.string.m3c_date_picker_today_description)
        val days = generateSequence(app.today.minusMonths(MONTHS)) { it.plusDays(1) }
        return days
            .takeWhile { it <= app.today.plusMonths(MONTHS) }
            .flatMapTo(mutableSetOf()) { day ->
                val millis = pickerMillis(day)
                val name = checkNotNull(formatter.formatDate(millis, Locale.getDefault(), forContentDescription = true))
                if (day == app.today) listOf("$today, $name") else listOf(name)
            }
    }

    @Test
    fun selectionSheet() {
        launchNotebook()
        tap("Süz")
        scrollClick("Konu")
        // Kısa ekranda sayfanın sonundaki düğme kaydırılmadan kurulmaz.
        revealText("Tamam")
        ScreenAuditor(
            compose,
            listOf("Süzme", "Alttan açılan seçim sayfası"),
            listOf("SEC-01", "SEC-02"),
            mapOf(
                "ders" to subjectValues,
                "tarih aralığı" to dateChipValues,
                "hata nedeni" to reasonValues,
                "seçenek" to titles,
            ),
            filterFragments,
        ).audit()
    }

    /** Gezintiden bağımsız kanıt: açılmış sayfanın içinde kaydırılır, gerçek dokunuşla seçilip kapatılır. */
    @Test
    fun selectionSheetIsScrolledAndAppliesTheChoice() {
        val topic = "Üçgenler"
        launchNotebook()
        tap("Süz")
        scrollClick("Konu")
        compose.waitForIdle()
        val sheet = compose.onNode(hasScrollToNodeAction() and hasAnyAncestor(isDialog()))

        sheet.performScrollToNode(hasText(topic))
        val choice = compose.onNode(hasText(topic) and isToggleable() and hasAnyAncestor(isDialog()))
        choice.assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        choice.assertIsOn()
        sheet.performScrollToNode(hasText("Tamam"))
        val done = compose.onNode(hasText("Tamam") and hasClickAction())
        done.assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()

        waitGone("Tamam")
        val chosen = app.entries.filter { name(it) == topic }
        click("${chosen.size} soruyu göster")
        assertListed(chosen)
    }

    @Test
    fun dateDialog() {
        openDateDialog()

        ScreenAuditor(
            compose,
            listOf("Süzme", "Tarih aralığı penceresi"),
            listOf("TAR-01", "TAR-02", "TAR-03"),
            mapOf(
                "ders" to subjectValues,
                "tarih aralığı" to dateChipValues,
                "hata nedeni" to reasonValues,
                "gün" to dayNames(),
            ),
            filterFragments,
            // Takvim 1900-2100 arasını kapsar; yalnız açıldığı aylar denetlenir.
            unwalked = hasScrollAction() and hasAnyAncestor(isDialog()),
        ).audit()
    }

    @Test
    @Covers("TAR-03")
    fun secondDayEndsTheRange() {
        val first: LocalDate = app.today.minusDays(1)
        openDateDialog()
        val days = DatePickerDriver(compose)

        days.click(first)
        days.click(app.today)
        click("Uygula")

        waitGone("Eklenme tarihi")
        val range = "${formatDay(first, app.today)} ile ${formatDay(app.today, app.today)} arası"
        waitText(range)
        compose.onNodeWithText(range).performScrollTo()
        shown("${formatDay(first, app.today)} ile ${formatDay(app.today, app.today)} arası")
    }

    @Test
    fun wideCardsAreNamedAfterTheirQuestion() {
        launchNotebook()
        ScreenAuditor(
            compose,
            listOf("Defter", "Ortak alt menü"),
            listOf("DEF-06"),
            mapOf("ders" to subjectValues, "soru" to titles),
            setOf("DEF-06"),
        ).audit()
    }

    private companion object {
        const val MONTHS = 3L
    }
}

/** Kaydırma aralığını hep sıfır bildiren liste de sonuna kadar gezilir. */
@RunWith(AndroidJUnit4::class)
class SilentScrollRangeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun itemsBelowTheFoldAreSeen() {
        compose.setContent {
            val silent = Modifier.semantics { verticalScrollAxisRange = ScrollAxisRange({ 0f }, { 0f }) }
            LazyColumn(silent.height(200.dp)) {
                items(20) { Button({}) { Text(if (it == 19) "Gizli" else "Say") } }
            }
        }
        val auditor = ScreenAuditor(compose, listOf("Örnek"), emptyList(), sampleValues, catalog = sampleCatalog)

        val message = assertThrows(AssertionError::class.java) { auditor.audit() }.message.orEmpty()

        assertTrue(message, message.contains("Listede yok: 'Gizli'"))
    }
}
