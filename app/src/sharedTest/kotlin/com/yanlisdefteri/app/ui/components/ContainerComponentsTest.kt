package com.yanlisdefteri.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ContainerComponentsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun rowsReportClicks() {
        val events = mutableListOf<String>()
        compose.setContent {
            YanlisDefteriTheme {
                Column {
                    ValueRow("Kitap", "Hepsi", { events += "value" })
                    SettingRow(AppIcons.Download, "Yedek al", { events += "setting" }, subtitle = "Son yedek yok")
                    BottomActionBar { AppButton("Kaydet", { events += "save" }) }
                }
            }
        }

        compose.onNodeWithText("Kitap").performClick()
        compose.onNodeWithText("Yedek al").performClick()
        compose.onNodeWithText("Kaydet").performClick()

        assertEquals(listOf("value", "setting", "save"), events)
    }

    @Test
    fun bottomNavSelectsItemsAndAdds() {
        var selected by mutableStateOf("home")
        var adds = 0
        val items =
            listOf(
                BottomNavItem("home", "Ana ekran", AppIcons.Home),
                BottomNavItem("notebook", "Defter", AppIcons.Book),
                BottomNavItem("topics", "Konular", AppIcons.Topics),
                BottomNavItem("a4", "A4", AppIcons.Page),
            )
        compose.setContent { YanlisDefteriTheme { BottomNavBar(items, selected, { selected = it }, { adds++ }) } }

        compose.onNodeWithText("Ana ekran").assertIsSelected()
        compose.onNodeWithText("Konular").performClick().assertIsSelected()
        compose.onNodeWithContentDescription("Soru ekle").performClick()

        assertEquals("topics", selected)
        assertEquals(1, adds)
    }

    @Test
    fun progressIsClampedIncludingNotANumber() {
        var progress by mutableFloatStateOf(0.6f)
        compose.setContent { YanlisDefteriTheme { ProgressBar(progress) } }

        val range = SemanticsProperties.ProgressBarRangeInfo
        listOf(0.6f to 0.6f, 2f to 1f, -1f to 0f, Float.NaN to 0f).forEach { (input, expected) ->
            progress = input
            compose
                .onNode(SemanticsMatcher.keyIsDefined(range))
                .assert(SemanticsMatcher.expectValue(range, ProgressBarRangeInfo(expected, 0f..1f)))
        }
    }

    @Test
    fun confirmDialogReportsBothChoices() {
        val events = mutableListOf<String>()
        compose.setContent {
            YanlisDefteriTheme {
                ConfirmDialog(
                    title = "Soru silinsin mi?",
                    message = "Geri alınamaz.",
                    confirmText = "Sil",
                    dismissText = "Vazgeç",
                    onConfirm = { events += "ok" },
                    onDismiss = { events += "no" },
                    destructive = true,
                )
            }
        }

        compose.onNodeWithText("Sil").performClick()
        compose.onNodeWithText("Vazgeç").performClick()

        assertEquals(listOf("ok", "no"), events)
    }

    @Test
    fun emptyStateShowsOptionalAction() {
        var clicks = 0
        compose.setContent {
            YanlisDefteriTheme {
                EmptyState(AppIcons.Book, "Boş", "Henüz kayıt yok", action = { AppButton("Yenile", { clicks++ }) })
            }
        }

        compose.onNodeWithText("Henüz kayıt yok").assertExists()
        compose.onNodeWithText("Yenile").performClick()

        assertEquals(1, clicks)
    }
}
