package com.yanlisdefteri.app.ui.settings

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

private val Loaded = ConnectionUiState(TEST_URL, TEST_KEY, TEST_MODEL, loaded = true)

/** Okunamayan ya da henüz bilinmeyen değerlerin ekranı. */
@RunWith(AndroidJUnit4::class)
class SettingsStateTest {
    @get:Rule
    val compose = createComposeRule()

    private var reloads = 0

    private fun show(state: SettingsUiState) {
        val actions = SettingsActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, onReload = { reloads++ })
        compose.setContent { YanlisDefteriTheme { SettingsScreen(state, actions) } }
    }

    @Test
    fun loadFailureLocksFieldsAndOffersRetry() {
        show(SettingsUiState(ConnectionUiState(storageError = StorageError.LOAD)))

        listOf("API adresi", "API anahtarı", "Model").forEach {
            compose.onNode(hasSetTextAction() and hasText(it)).assertDoesNotExist()
            compose.onNodeWithText(it).assertIsNotEnabled()
        }
        compose.onNodeWithText("Dene").assertIsNotEnabled()
        compose.onNodeWithText("Kayıtlı bağlantı bilgileri okunamadı.").assertIsDisplayed()
        compose.onNodeWithText("Yeniden dene").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, reloads)
    }

    @Test
    fun unreadThemeAndBackupAreNotPresentedAsDefaults() {
        show(SettingsUiState(Loaded))

        listOf("Telefona uy", "Açık", "Koyu").forEach { compose.onNodeWithText(it).assertIsNotSelected() }
        compose.onNodeWithText("Henüz yedek alınmadı").assertDoesNotExist()
        compose.onNodeWithText("Son yedek", substring = true).assertDoesNotExist()
    }

    @Test
    fun knownMissingBackupIsSaid() {
        show(SettingsUiState(Loaded, lastBackup = LastBackup.Known(null)))

        compose.onNodeWithText("Henüz yedek alınmadı").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun backupFromAnotherYearShowsTheYear() {
        show(
            SettingsUiState(
                Loaded,
                lastBackup = LastBackup.Known(LocalDate.of(2025, 12, 20)),
                today = LocalDate.of(2026, 12, 26),
            ),
        )

        compose.onNodeWithText("Son yedek 20 Aralık 2025").performScrollTo().assertIsDisplayed()
    }
}
