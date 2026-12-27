package com.yanlisdefteri.app.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InputComponentsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun chipGridMarksSelectionAndReportsOption() {
        var selected by mutableStateOf("Bu ay")
        compose.setContent {
            YanlisDefteriTheme {
                ChipGrid(listOf("Bu hafta", "Bu ay", "Hepsi"), { it }, { it == selected }, { selected = it })
            }
        }

        compose.onNodeWithText("Bu ay").assertIsSelected()
        compose.onNodeWithText("Hepsi").assertIsNotSelected().assertHeightIsAtLeast(44.dp).performClick()

        compose.onNodeWithText("Hepsi").assertIsSelected()
        compose.onNodeWithText("Bu ay").assertIsNotSelected()
    }

    @Test
    fun checkboxRowTogglesBothWays() {
        var checked by mutableStateOf(false)
        compose.setContent {
            YanlisDefteriTheme { CheckboxRow("Karekod ekle", checked, { checked = it }, subtitle = "Kâğıtta görünür") }
        }

        compose.onNodeWithText("Karekod ekle").assertIsOff().performClick().assertIsOn()
        compose.onNodeWithText("Karekod ekle").performClick().assertIsOff()
    }

    @Test
    fun stepperStaysInsideRange() {
        var value by mutableIntStateOf(9)
        compose.setContent {
            YanlisDefteriTheme { Stepper(value, { value = it }, 8..12, valueText = "$value mm", step = 3) }
        }

        compose.onNodeWithContentDescription("Azalt").performClick().assertIsNotEnabled()
        assertEquals(8, value)

        compose.onNodeWithContentDescription("Artır").performClick().performClick()
        compose.onNodeWithContentDescription("Artır").assertIsNotEnabled()
        compose.onNodeWithText("12 mm").assertExists()
    }

    @Test
    fun textFieldKeepsLabelAndTypedText() {
        var text by mutableStateOf("")
        compose.setContent { YanlisDefteriTheme { AppTextField(text, { text = it }, "Başlık") } }

        compose.onNode(hasSetTextAction()).performTextInput("Matematik yanlışları")

        compose.onNode(hasSetTextAction()).assertTextContains("Matematik yanlışları").assertTextContains("Başlık")
        assertEquals("Matematik yanlışları", text)
    }

    @Test
    fun textFieldShowsAndAnnouncesErrorOnlyWhenGiven() {
        var error by mutableStateOf<String?>("Adres geçersiz")
        compose.setContent { YanlisDefteriTheme { AppTextField("x", {}, "Adres", errorText = error) } }

        compose.onNode(hasSetTextAction()).assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Adres geçersiz"))
        compose.onNode(hasSetTextAction()).assertTextContains("Adres geçersiz")

        error = null
        compose.onNode(hasSetTextAction()).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Error))
        compose.onNodeWithText("Adres geçersiz").assertDoesNotExist()
    }

    @Test
    fun segmentedControlSelectsTab() {
        var index by mutableIntStateOf(0)
        compose.setContent {
            YanlisDefteriTheme { SegmentedControl(listOf("Konular", "Kitaplar"), index, { index = it }) }
        }

        compose.onNodeWithText("Kitaplar").assertIsNotSelected().performClick().assertIsSelected()

        assertEquals(1, index)
        compose.onNodeWithText("Konular").assertIsNotSelected()
    }
}
