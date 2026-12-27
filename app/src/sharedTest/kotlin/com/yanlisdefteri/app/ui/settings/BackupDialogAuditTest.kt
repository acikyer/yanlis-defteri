package com.yanlisdefteri.app.ui.settings // kural-muaf(KT_EMPTY_TEST): assert audit yardımcısındadır

import android.net.Uri
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Yedek pencerelerinin düğmeleri listede, adlı ve dokunulabilir boyda olmalıdır. */
@RunWith(AndroidJUnit4::class)
open class BackupDialogAuditTest {
    @get:Rule
    val compose = createComposeRule()

    private fun audit(
        state: BackupUiState,
        vararg expected: String,
    ) {
        compose.setContent { YanlisDefteriTheme { BackupDialogs(state, {}, {}, {}) } }

        val matched = ScreenAuditor(compose, listOf("Ayarlar"), expected.toList()).audit().matched.map { it.code }

        assertEquals(expected.toList(), matched.sorted())
    }

    @Test
    fun restoreConfirmation() =
        audit(BackupUiState.ConfirmRestore(Uri.parse("content://ornek.test/yedek")), "AYR-16", "AYR-17")

    @Test
    fun backupProgress() = audit(BackupUiState.Running(BackupOperation.CREATE, 0.4f), "AYR-15")

    @Test
    fun result() = audit(BackupUiState.Succeeded(BackupOperation.CREATE), "AYR-18")
}
