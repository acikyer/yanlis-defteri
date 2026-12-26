package com.yanlisdefteri.app.ui.settings

import android.net.Uri
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.settings.BackupError
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupDialogsTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    @Test
    fun confirmDialogButtonsReport() {
        showDialog(BackupUiState.ConfirmRestore(Uri.parse("content://ornek.test/yedek")))

        compose.onNodeWithText("Şu anki defterin silinir, yerine yedektekiler gelir.").assertIsDisplayed()
        compose.onNodeWithText("Geri yükle").performClick()
        compose.onNodeWithText("Vazgeç").performClick()

        assertEquals(listOf("confirm", "dismiss"), calls)
    }

    @Test
    fun onlyBackupProgressCanBeCancelled() {
        val state = mutableStateOf(BackupUiState.Running(BackupOperation.CREATE, 0.4f))
        compose.setContent {
            YanlisDefteriTheme { BackupDialogs(state.value, {}, { calls += "cancel" }, {}) }
        }

        compose.onNodeWithText("Yedek alınıyor").assertIsDisplayed()
        compose.onNodeWithContentDescription("Yedek alma ilerlemesi").assertExists()
        compose.onNodeWithText("İptal").performClick()
        state.value = BackupUiState.Running(BackupOperation.RESTORE, null)

        compose.onNodeWithText("Geri yükleniyor").assertIsDisplayed()
        compose.onNodeWithText("İptal").assertDoesNotExist()
        compose
            .onNodeWithContentDescription("Geri yükleme ilerlemesi")
            .assertRangeInfoEquals(ProgressBarRangeInfo.Indeterminate)
        assertEquals(listOf("cancel"), calls)
    }

    @Test
    fun cancellingSaysSoAndOffersNothingToPress() {
        showDialog(BackupUiState.Cancelling)

        compose.onNodeWithText("İptal ediliyor").assertIsDisplayed()
        compose.onNode(hasClickAction()).assertDoesNotExist()
    }

    @Test
    fun resultDialogsExplainEveryOutcome() {
        val outcomes =
            mapOf(
                BackupUiState.Succeeded(BackupOperation.CREATE) to "Yedek alındı",
                BackupUiState.Succeeded(BackupOperation.RESTORE) to "API anahtarı yedekte bulunmaz; bağlantı",
                BackupUiState.Failed(BackupOperation.CREATE, BackupError.NO_SPACE) to "Telefonda yeterli boş yer yok.",
                BackupUiState.Failed(BackupOperation.RESTORE, BackupError.UNREADABLE) to "Dosyaya erişilemedi.",
                BackupUiState.Failed(BackupOperation.RESTORE, BackupError.NOT_A_BACKUP) to "yedeği değil",
                BackupUiState.Failed(BackupOperation.RESTORE, BackupError.CORRUPT) to "Yedek dosyası bozuk.",
                BackupUiState.Failed(BackupOperation.RESTORE, BackupError.NEWER_VERSION) to "daha yeni bir sürümünden",
                BackupUiState.Failed(BackupOperation.RESTORE, BackupError.TOO_LARGE) to "boyuttan büyük",
            )
        val state = mutableStateOf<BackupUiState>(BackupUiState.Idle)
        compose.setContent {
            YanlisDefteriTheme { BackupDialogs(state.value, {}, {}, { calls += "ok" }) }
        }

        outcomes.forEach { (outcome, message) ->
            state.value = outcome
            compose.onNodeWithText(message, substring = true).assertIsDisplayed()
            compose.onNodeWithText("Tamam").performClick()
        }
        assertEquals(outcomes.size, calls.size)
    }

    @Test
    fun skippedFilesAreSaidUnderTheSuccessTitle() {
        showDialog(BackupUiState.Succeeded(BackupOperation.CREATE, missingFiles = 3))

        compose.onNodeWithText("Yedek alındı").assertIsDisplayed()
        compose.onNodeWithText("3 fotoğraf dosyası bulunamadığı için yedeğe girmedi.").assertIsDisplayed()
    }

    @Test
    fun completeBackupSaysNothingAboutSkippedFiles() {
        showDialog(BackupUiState.Succeeded(BackupOperation.CREATE))

        compose.onNodeWithText("yedeğe girmedi", substring = true).assertDoesNotExist()
    }

    @Test
    fun restoreDialogScreenshot() {
        val files =
            compose.captureScreen("settings-restore-confirm") {
                BackupDialogs(BackupUiState.ConfirmRestore(Uri.EMPTY), {}, {}, {})
            }

        assertTrue(files.all { it.length() > 0 })
    }

    private fun showDialog(state: BackupUiState) {
        compose.setContent {
            YanlisDefteriTheme { BackupDialogs(state, { calls += "confirm" }, { calls += "cancel" }, { calls += "dismiss" }) }
        }
    }
}
