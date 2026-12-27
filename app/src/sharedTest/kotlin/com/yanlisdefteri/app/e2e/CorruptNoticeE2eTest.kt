package com.yanlisdefteri.app.e2e

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.data.db.AppDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

private const val NOTICE = "Defter dosyası bozulmuştu. Kopyası saklandı."
private const val CONFIRM = "Kopya silinsin mi?"

/** Bozuk defter uyarısının düğmeleri; kopya diskte gerçek dosyadır. */
@RunWith(AndroidJUnit4::class)
class CorruptNoticeE2eTest : SettingsE2eBase() {
    private lateinit var copy: File
    private lateinit var journal: File

    @Before
    fun setAsideACopy() {
        val database = application.getDatabasePath(AppDatabase.NAME)
        assertTrue(database.exists())
        copy = File("${database.path}.corrupt-1").apply { writeText("bozuk") }
        journal = File("${copy.path}-wal").apply { writeText("günlük") }
        Intents.init()
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null))
    }

    @After
    fun removeTheCopy() {
        Intents.release()
        copy.delete()
        journal.delete()
    }

    private fun openHomeWithNotice() {
        launchHome()
        waitText(NOTICE)
    }

    private fun pickRequests() = Intents.getIntents().count { it.action == Intent.ACTION_OPEN_DOCUMENT }

    @Test
    @Covers("ANA-12")
    fun restoreOpensTheBackupScreenAndAsksForAFileOnce() {
        openHomeWithNotice()

        scrollClick("Yedekten geri yükle")

        waitUntil { pickRequests() == 1 }
        intended(hasAction(Intent.ACTION_OPEN_DOCUMENT))
        waitText("Yapay zekâ bağlantısı")
        onActivity { it.recreate() }
        waitText("Yapay zekâ bağlantısı")
        assertEquals(1, pickRequests())
    }

    @Test
    @Covers("ANA-13")
    fun deleteCopyAsksFirst() {
        openHomeWithNotice()

        scrollClick("Kopyayı sil")

        shown(CONFIRM)
        assertTrue(copy.exists())
    }

    @Test
    @Covers("ANA-14")
    fun confirmingDeletesTheCopyFromDiskAndRemovesTheNotice() {
        openHomeWithNotice()
        scrollClick("Kopyayı sil")

        click("Sil")

        waitGone(NOTICE)
        absent(CONFIRM)
        assertFalse(copy.exists())
        assertFalse(journal.exists())
    }

    @Test
    @Covers("ANA-15")
    fun cancellingKeepsTheCopyAndTheNotice() {
        openHomeWithNotice()
        scrollClick("Kopyayı sil")

        click("Vazgeç")

        waitGone(CONFIRM)
        assertEquals(1, compose.onAllNodesWithText(NOTICE).fetchSemanticsNodes().size)
        assertTrue(copy.exists())
        assertTrue(journal.exists())
    }
}
