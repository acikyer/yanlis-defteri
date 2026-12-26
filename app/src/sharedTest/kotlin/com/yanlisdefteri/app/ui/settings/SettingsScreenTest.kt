package com.yanlisdefteri.app.ui.settings

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.settings.ConnectionError
import com.yanlisdefteri.app.settings.ThemeMode
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

private val Filled = ConnectionUiState(TEST_URL, TEST_KEY, TEST_MODEL, loaded = true)

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    private val actions =
        SettingsActions(
            onBack = { calls += "back" },
            onUrlChange = { calls += "url:$it" },
            onKeyChange = { calls += "key:$it" },
            onModelChange = { calls += "model:$it" },
            onTest = { calls += "test" },
            onThemeSelect = { calls += "theme:$it" },
            onOpenLayout = { calls += "layout" },
            onOpenGoal = { calls += "goal" },
            onOpenReports = { calls += "reports" },
            onBackup = { calls += "backup" },
            onRestore = { calls += "restore" },
            onReload = { calls += "reload" },
        )

    private fun show(state: SettingsUiState) {
        compose.setContent { YanlisDefteriTheme { SettingsScreen(state, actions) } }
    }

    @Test
    fun everyButtonAndRowReportsItsAction() {
        show(SettingsUiState(Filled))

        compose.onNodeWithContentDescription("Geri").performClick()
        listOf("Dene", "Telefona uy", "Açık", "Koyu").forEach {
            compose.onNodeWithText(it).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        }
        listOf("A4 düzeni", "Tekrar hedefi", "Haftalık karneler", "Yedek al", "Yedekten geri yükle").forEach {
            compose.onNodeWithText(it).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        }

        assertEquals(
            listOf("back", "test", "theme:SYSTEM", "theme:LIGHT", "theme:DARK", "layout", "goal", "reports", "backup", "restore"),
            calls,
        )
    }

    @Test
    fun fieldsReportTypingAndKeyIsMasked() {
        show(SettingsUiState(ConnectionUiState(loaded = true)))

        compose.onNode(hasSetTextAction() and hasText("API adresi")).performTextInput("a")
        compose.onNode(hasSetTextAction() and hasText("API anahtarı")).performTextInput("b")
        compose.onNode(hasSetTextAction() and hasText("Model")).performTextInput("c")

        assertTrue(calls.containsAll(listOf("url:a", "key:b", "model:c")))
        compose
            .onNode(hasSetTextAction() and hasText("API anahtarı"))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
    }

    @Test
    fun invalidAddressExplainsAndDisablesTest() {
        show(SettingsUiState(Filled.copy(apiUrl = "http://ornek.test")))

        compose.onNodeWithText("Adres https:// ile başlayan geçerli bir adres olmalı.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Dene").assertIsNotEnabled()
    }

    @Test
    fun runningDisablesButtonAndSubtitlesShow() {
        show(
            SettingsUiState(
                Filled.copy(check = ConnectionCheck.Running),
                theme = ThemeMode.DARK,
                lastBackup = LastBackup.Known(LocalDate.of(2026, 12, 20)),
                today = LocalDate.of(2026, 12, 26),
                subtitles = SettingsSubtitles("İki sütun", "Günde 10 soru", "Son karne 20 Aralık"),
            ),
        )

        compose.onNodeWithText("Deneniyor").assertIsNotEnabled()
        compose.onNodeWithText("Koyu").assertIsSelected()
        listOf("İki sütun", "Günde 10 soru", "Son karne 20 Aralık", "Son yedek 20 Aralık", "Dosya seç").forEach {
            compose.onNodeWithText(it).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun everyConnectionResultHasItsOwnMessage() {
        val messages =
            mapOf(
                ConnectionCheck.Success to "Bağlantı çalışıyor",
                ConnectionCheck.Failed(ConnectionError.NO_INTERNET) to "İnternet bağlantısı yok.",
                ConnectionCheck.Failed(ConnectionError.TIMEOUT) to "Sunucu zamanında cevap vermedi.",
                ConnectionCheck.Failed(ConnectionError.KEY_REJECTED) to "API anahtarı kabul edilmedi.",
                ConnectionCheck.Failed(ConnectionError.MODEL_NOT_FOUND) to "Model bulunamadı.",
                ConnectionCheck.Failed(ConnectionError.SERVER_ERROR) to "Sunucu hata verdi. Biraz sonra yeniden dene.",
                ConnectionCheck.Failed(ConnectionError.UNEXPECTED_RESPONSE) to
                    "Sunucudan beklenmeyen bir cevap geldi. Adresi kontrol et.",
            )
        val state = mutableStateOf<ConnectionCheck>(ConnectionCheck.Idle)
        compose.setContent {
            YanlisDefteriTheme { SettingsScreen(SettingsUiState(Filled.copy(check = state.value)), actions) }
        }

        messages.forEach { (check, message) ->
            state.value = check
            compose.onNodeWithText(message).assertIsDisplayed()
            compose.onNodeWithText("Dene").assertIsEnabled()
        }
    }

    @Test
    fun storageErrorsAreVisible() {
        show(SettingsUiState(Filled.copy(storageError = StorageError.SAVE), themeSaveFailed = true))

        compose.onNodeWithText("Bağlantı bilgileri kaydedilemedi.").assertIsDisplayed()
        compose.onNodeWithText("Görünüm seçimi kaydedilemedi.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun screenshotsMatchDesignInBothThemes() {
        val files =
            compose.captureScreen("settings") {
                SettingsScreen(
                    SettingsUiState(
                        Filled.copy(check = ConnectionCheck.Success),
                        theme = ThemeMode.SYSTEM,
                        lastBackup = LastBackup.Known(LocalDate.of(2026, 12, 20)),
                today = LocalDate.of(2026, 12, 26),
                        subtitles =
                            SettingsSubtitles("İki sütun, karekod açık", "Günde 10 soru, bildirim 18.00", "Son karne 20 Aralık"),
                    ),
                    actions,
                )
            }

        compose.onNodeWithText("Henüz yedek alınmadı").assertDoesNotExist()
        assertTrue(files.all { it.length() > 0 })
    }
}
