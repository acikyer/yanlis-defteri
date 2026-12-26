package com.yanlisdefteri.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ButtonAndHeaderTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun everyButtonKindIsTallEnoughAndReportsClicks() {
        val clicked = mutableListOf<ButtonKind>()
        compose.setContent {
            YanlisDefteriTheme {
                Column {
                    ButtonKind.entries.forEach { kind -> AppButton(kind.name, { clicked += kind }, kind = kind) }
                }
            }
        }

        ButtonKind.entries.forEach { kind ->
            compose.onNodeWithText(kind.name).assertHeightIsAtLeast(52.dp).performClick()
        }

        assertEquals(ButtonKind.entries, clicked)
    }

    @Test
    fun disabledButtonIgnoresClicks() {
        var clicks = 0
        compose.setContent { YanlisDefteriTheme { AppButton("Kaydet", { clicks++ }, enabled = false) } }

        compose.onNodeWithText("Kaydet").assertIsNotEnabled().performClick()

        assertEquals(0, clicks)
    }

    @Test
    fun iconButtonHasDescriptionAndTouchTarget() {
        var clicks = 0
        compose.setContent { YanlisDefteriTheme { AppIconButton(AppIcons.Share, "Paylaş", { clicks++ }) } }

        compose
            .onNodeWithContentDescription("Paylaş")
            .assertTouchWidthIsEqualTo(48.dp)
            .assertTouchHeightIsEqualTo(48.dp)
            .performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun headerShowsSubtitleBackAndActions() {
        val events = mutableListOf<String>()
        compose.setContent {
            YanlisDefteriTheme {
                TopHeader("Süz", subtitle = "5 soru", onBack = { events += "back" }) {
                    AppIconButton(AppIcons.Search, "Ara", { events += "search" })
                }
            }
        }

        compose.onNodeWithText("5 soru").assertExists()
        compose.onNodeWithContentDescription("Geri").assertHasClickAction().performClick()
        compose.onNodeWithContentDescription("Ara").performClick()

        assertEquals(listOf("back", "search"), events)
    }

    @Test
    fun rootHeaderHasNoBackButton() {
        compose.setContent { YanlisDefteriTheme { TopHeader("Defter") } }

        compose.onNodeWithText("Defter").assertExists()
        compose.onNodeWithContentDescription("Geri").assertDoesNotExist()
    }
}
