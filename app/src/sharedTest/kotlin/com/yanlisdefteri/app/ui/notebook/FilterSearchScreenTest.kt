package com.yanlisdefteri.app.ui.notebook

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.TODAY
import com.yanlisdefteri.app.testing.testCurriculum
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.notebook.DateFilter
import com.yanlisdefteri.core.notebook.EntryFilter
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class FilterSearchScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val all = drawnSamples()
    private var filter by mutableStateOf(EntryFilter())
    private val events = mutableListOf<String>()

    private fun showFilter() =
        compose.show {
            FilterScreen(filter, all, TODAY, { filter = it }, { events.add("apply") }, { events.add("back") })
        }

    private fun click(text: String) = compose.onNodeWithText(text).performClick()

    private fun scrollClick(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    @Test
    fun chipsChangeTheDraftAndTheLiveCount() {
        showFilter()
        compose.onNodeWithText("4 soruyu göster").assertIsDisplayed()

        click("Matematik")
        compose.onNodeWithText("Matematik").assertIsSelected()
        compose.onNodeWithText("2 soruyu göster").assertIsDisplayed()
        scrollClick("İşlem hatası")
        scrollClick("Dikkatsizlik")
        assertEquals(setOf(MistakeReason.CALCULATION, MistakeReason.CARELESSNESS), filter.reasons)
        click("1 soruyu göster")
        click("Temizle")
        assertEquals(EntryFilter(), filter)
        compose.onNodeWithContentDescription("Geri").performClick()

        assertEquals(listOf("apply", "back"), events)
    }

    @Test
    fun dateChipsSelectOneRangeAndEmptyResultDisablesTheButton() {
        showFilter()

        scrollClick("Bu hafta")
        assertEquals(DateFilter.ThisWeek, filter.date)
        scrollClick("Bu ay")
        compose.onNodeWithText("Bu ay").assertIsSelected()
        compose.onNode(hasText("Hepsi") and isSelectable()).performScrollTo().performClick()
        assertEquals(DateFilter.All, filter.date)
        scrollClick("İngilizce")

        compose.onNodeWithText("Uyan soru yok").assertIsNotEnabled()
    }

    @Test
    fun datePickerAppliesTheChosenDaysWithoutShifting() {
        val range = DateFilter.Custom(TODAY.minusDays(3), TODAY.minusDays(1))
        filter = EntryFilter(date = range)
        showFilter()

        scrollClick("Tarih seç")
        click("Uygula")

        assertEquals(range, filter.date)
        compose.onNodeWithText("22 Aralık ile 24 Aralık arası").assertIsDisplayed()
        scrollClick("Tarih seç")
        click("Vazgeç")
        assertEquals(range, filter.date)
    }

    @Test
    fun rowsOpenSheetsForTopicBookAndTest() {
        showFilter()

        click("Konu")
        click("Olasılık")
        click("Basınç")
        click("Tamam")
        compose.onNodeWithText("Olasılık, Basınç", substring = true).assertExists()
        assertEquals(setOf("Olasılık", "Basınç"), filter.topicIds)

        click("Kitap")
        click("Yeni nesil deneme")
        assertEquals("Yeni nesil deneme", filter.book)
        click("Test")
        compose.onNodeWithText("Test 62").assertDoesNotExist()
        click("Deneme 3")
        assertEquals("Deneme 3", filter.test)
        compose.onNodeWithText("1 soruyu göster").assertIsDisplayed()
    }

    @Test
    fun filterScreenshots() {
        val reasons = setOf(MistakeReason.CALCULATION)
        filter = EntryFilter(Subject.MATH, setOf("Olasılık"), date = DateFilter.ThisMonth, reasons = reasons)
        compose.capture("filter") { FilterScreen(filter, all, TODAY, {}, {}, {}) }
    }

    @Test
    fun filterSmallScreenWithLargeText() =
        compose.capture("filter-small") { SmallLargeText { FilterScreen(filter, all, TODAY, {}, {}, {}) } }

    @Test
    fun searchFocusesFieldAndFindsByTurkishLetters() {
        compose.show { SearchScreen(all, testCurriculum, TODAY, { events.add("open $it") }, { events.add("back") }) }
        compose.onNode(hasSetTextAction()).assertIsFocused()
        compose.onNodeWithText("Ders, konu, kitap, test ya da hata nedeni yaz", substring = true).assertIsDisplayed()

        compose.onNode(hasSetTextAction()).performTextInput("İŞLEM")
        compose.onNodeWithText("1 soru bulundu", substring = true).assertIsDisplayed()
        click("Olasılık")
        compose.onNode(hasSetTextAction()).performTextReplacement("zzz")
        compose.onNodeWithText("Aramana uyan soru yok.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Geri").performClick()

        assertEquals(listOf("open 1", "back"), events)
    }

    @Test
    fun searchScreenshots() {
        compose.capture("search") {
            SearchScreen(all, testCurriculum, TODAY, {}, {}, initialQuery = "deneme")
        }
        compose.onNodeWithText("1 soru bulundu", substring = true).assertIsDisplayed()
    }

    @Test
    fun selectedTopicWithoutQuestionsIsNamedAndListed() {
        filter = EntryFilter(topicIds = setOf("Üslü İfadeler"))
        compose.show { FilterScreen(filter, all, TODAY, { filter = it }, {}, {}, curriculum = testCurriculum) }

        compose.onNodeWithText("Üslü İfadeler").assertIsDisplayed()
        click("Konu")
        compose.onNode(hasText("Üslü İfadeler") and isToggleable()).assertIsOn().performClick()

        assertEquals(emptySet<String>(), filter.topicIds)
    }
}
