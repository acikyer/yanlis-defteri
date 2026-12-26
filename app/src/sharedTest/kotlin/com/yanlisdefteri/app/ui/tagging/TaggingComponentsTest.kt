package com.yanlisdefteri.app.ui.tagging

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TaggingComponentsTest {
    @get:Rule
    val compose = createComposeRule()

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    @Test
    fun subjectGridReportsSubjectBehindShortLabel() {
        var selected by mutableStateOf<Subject?>(null)
        compose.setContent { YanlisDefteriTheme { SubjectGrid(selected, { selected = it }) } }

        compose.onNodeWithText("İnkılap Tarihi").assertIsNotSelected().performClick().assertIsSelected()

        assertEquals(Subject.HISTORY, selected)
    }

    @Test
    fun topicListGroupsByUnitAndUsesRadioOrCheckboxRole() {
        val topics = listOf(TopicOption("a", "Üçgenler", "Geometri"), TopicOption("b", "Olasılık", "Veri"))
        var multi by mutableStateOf(false)
        var selected by mutableStateOf(setOf("a"))
        compose.setContent {
            YanlisDefteriTheme {
                Column { TopicList(topics, selected, { selected = selected + it }, multiSelect = multi) }
            }
        }

        compose.onNodeWithText("Geometri").assertExists()
        compose.onNodeWithText("Veri").assertExists()
        compose.onNodeWithText("Üçgenler").assertIsSelected().assert(hasRole(Role.RadioButton))

        compose.runOnUiThread { multi = true }

        compose.onNodeWithText("Olasılık").assertIsOff().assert(hasRole(Role.Checkbox)).performClick().assertIsOn()
    }

    @Test
    fun bookListShowsSubtitleAndReportsTappedId() {
        val books =
            listOf(
                BookOption("b1", "Soru bankası", Subject.MATH, lastUsed = true),
                BookOption("b2", "Deneme", Subject.SCIENCE, lastUsed = false),
            )
        var tapped: String? = null
        compose.setContent { YanlisDefteriTheme { BookList(books, "b1", { tapped = it }) } }

        compose.onNodeWithText("Son kullandığın").assertExists()
        compose.onNodeWithText("Soru bankası").assertIsSelected()
        compose.onNodeWithText("Fen Bilimleri").assertExists()
        compose.onNodeWithText("Deneme").assertIsNotSelected().performClick()

        assertEquals("b2", tapped)
    }

    @Test
    fun mistakeReasonChipsAllowSeveralSelections() {
        var selected by mutableStateOf(setOf<MistakeReason>())
        compose.setContent {
            YanlisDefteriTheme { MistakeReasonChips(selected, { selected = selected + it }) }
        }

        compose.onNodeWithText("Süre").performClick().assertIsSelected()
        compose.onNodeWithText("Bilgi eksiği").performClick().assertIsSelected()

        assertEquals(setOf(MistakeReason.TIME, MistakeReason.MISSING_KNOWLEDGE), selected)
    }
}
