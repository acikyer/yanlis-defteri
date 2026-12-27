package com.yanlisdefteri.app.e2e

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.onNodeWithText
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.hasExtra
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.sheet.SheetLayout
import com.yanlisdefteri.data.settings.ThemeMode
import com.yanlisdefteri.data.settings.UserPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.allOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val CONFIRM = "Yedekten geri yüklensin mi?"
private const val RESTORED = "Geri yüklendi"
private const val FAILED = "Geri yüklenemedi"

/** Yedek al ve geri yükle düğmeleri; yalnız sistemin dosya seçicisi sahtedir. */
@Suppress("TooManyFunctions") // Her test bir düğme ya da akıştır.
@RunWith(AndroidJUnit4::class)
@Seeded(Seed.EMPTY)
class BackupE2eTest : SettingsE2eBase() {
    private val container get() = app.container
    private val backupName get() = "yanlis-defteri-${app.today}.zip"
    private val file by lazy { File(application.cacheDir, "secici/$backupName").also { it.parentFile?.mkdirs() } }

    @Before
    fun setUp() = Intents.init()

    @After
    fun tearDown() {
        Intents.release()
    }

    private fun picked(uri: Uri) = Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(uri))

    private fun open() {
        intending(hasAction(Intent.ACTION_CREATE_DOCUMENT)).respondWith(picked(Uri.fromFile(file)))
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(picked(Uri.fromFile(file)))
        launchSettings()
    }

    private fun backUp() {
        pressText("Yedek al")
        waitText("Yedek alındı")
        pressText("Tamam")
    }

    private fun ids() = runBlocking { container.data.questions.observeEntries().first() }.map { it.id }.toSet()

    private fun deleteAll() = runBlocking { container.data.questions.delete(ids().toList()) }

    private fun restore() {
        pressText("Yedekten geri yükle")
        waitText(CONFIRM)
        pressText("Geri yükle")
    }

    @Test
    @Covers("AYR-09", "AYR-18")
    fun backupCreatesTheFileDatesItAndOkClosesTheResult() {
        app.seedNotebook()
        open()
        waitText("Henüz yedek alınmadı")

        pressText("Yedek al")

        waitText("Yedek alındı")
        intended(allOf(hasAction(Intent.ACTION_CREATE_DOCUMENT), hasExtra(Intent.EXTRA_TITLE, backupName)))
        val entries = unzip(file.readBytes())
        assertTrue(entries.keys.containsAll(listOf("header.json", "data.json", "settings.json", "manifest.json")))
        assertEquals(9, entries.keys.count { it.startsWith("files/") })

        pressText("Tamam")

        compose.onNodeWithText("Yedek alındı").assertDoesNotExist()
        waitText("Son yedek ${dayText(app.today)}")
    }

    @Test
    @Covers("AYR-17")
    fun dismissingTheConfirmationKeepsTheNotebook() {
        app.seedNotebook()
        open()
        backUp()
        deleteAll()
        val before = container.dump()

        pressText("Yedekten geri yükle")
        waitText(CONFIRM)
        pressText("Vazgeç")

        waitGone(CONFIRM)
        assertEquals(before, container.dump())
        assertTrue(ids().isEmpty())
    }

    private fun bookNames() = runBlocking { container.data.books.observe().first() }.map { it.name }.sorted()

    /** Varsayılandan farklı; geri yüklemenin varsayılana dönmediği de görülür. */
    private fun backedUp(preferences: UserPreferences) =
        preferences.copy(
            dailyGoal = 7,
            reminderMinutes = 600,
            themeMode = ThemeMode.LIGHT,
            sheet = preferences.sheet.copy(layout = SheetLayout.CUTOUT, showQr = false),
        )

    private fun changeBooksAndSettings() =
        runBlocking {
            val book =
                container.data.books
                    .observe()
                    .first()
                    .single()
            container.data.books.update(book.id, "Değişen Kitap", book.subject)
            container.data.books.add("Sonradan Eklenen", Subject.SCIENCE)
            container.data.settings.setConnection("https://ornek.test/v1", "baska-model")
            container.data.settings.updatePreferences {
                it.copy(
                    dailyGoal = 30,
                    reminderEnabled = false,
                    reminderMinutes = 1200,
                    themeMode = ThemeMode.DARK,
                    sheet = it.sheet.copy(layout = SheetLayout.SOLUTION_SPACE, showQr = true),
                )
            }
        }

    @Test
    @Covers("AKIS-26", "AYR-10", "AYR-16")
    fun backupDeleteRestoreBringsEverythingBackWithoutTheKey() {
        val seeded = app.seedNotebook()
        runBlocking {
            container.data.settings.setConnection("https://ornek.test/v1", FakeAiServer.MODEL)
            container.data.settings.setApiKey(FakeAiServer.KEY)
            container.data.settings.updatePreferences { backedUp(it) }
        }
        val books = bookNames()
        val before = container.dump(ignoreNames = true)
        open()
        backUp()
        unzip(file.readBytes()).forEach { (name, bytes) ->
            assertFalse("$name anahtarı içeriyor", String(bytes, Charsets.ISO_8859_1).contains(FakeAiServer.KEY))
        }
        deleteAll()
        changeBooksAndSettings()
        assertNotEquals(books, bookNames())
        assertNotEquals(before, container.dump(ignoreNames = true))

        pressText("Yedekten geri yükle")
        waitText(CONFIRM)
        compose.onNodeWithText("Şu anki defterin silinir, yerine yedektekiler gelir.").assertExists()
        intended(hasAction(Intent.ACTION_OPEN_DOCUMENT))
        assertTrue(ids().isEmpty())
        pressText("Geri yükle")

        waitText(RESTORED)
        assertEquals(before, container.dump(ignoreNames = true))
        assertEquals(seeded.toSet(), ids())
        assertEquals(books, bookNames())
        val restored = runBlocking { container.data.settings.settings.first() }
        assertEquals(FakeAiServer.MODEL, restored.model)
        assertEquals(backedUp(UserPreferences()), restored.preferences)
        val first = runBlocking { checkNotNull(container.data.questions.get(seeded.first())) }
        assertEquals("mat.uslu-ifadeler", first.topicId)
        assertEquals("Test 3", first.testName)
        assertEquals(1, first.streak)
        assertTrue(container.data.files.file(first.imageFile).length() > 0)
    }

    private fun assertRestoreRefused(
        bytes: ByteArray,
        message: String,
    ) {
        file.writeBytes(bytes)
        val before = container.dump()

        restore()

        waitText(FAILED)
        waitText(message)
        pressText("Tamam")
        compose.onNodeWithText(FAILED).assertDoesNotExist()
        assertEquals(before, container.dump())
    }

    /** Döküm değişmiş, listedeki özet eski kalmış bir yedek. */
    private fun tampered(backup: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            unzip(backup).forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(if (name == "data.json") String(bytes).replace("Test 3", "Test 9").toByteArray() else bytes)
            }
        }
        return output.toByteArray()
    }

    @Test
    @Covers("AKIS-27", "AYR-10")
    fun halfWrittenAndDamagedFilesChangeNothing() {
        app.seedNotebook()
        open()
        backUp()
        val backup = file.readBytes()
        // Defter yedekten farklı olsun ki yanlışlıkla geri yükleme de görülsün.
        runBlocking { container.addQuestion("yedekten sonra") }

        assertRestoreRefused(backup.copyOf(backup.size / 2), "Yedek dosyası bozuk.")
        assertRestoreRefused(tampered(backup), "Yedek dosyası bozuk.")
        assertRestoreRefused("bu bir yedek değil".toByteArray(), "Bu dosya bir Yanlış Defteri yedeği değil.")
        assertRestoreRefused(ByteArray(0), "Bu dosya bir Yanlış Defteri yedeği değil.")
        assertEquals(4, ids().size)
    }
}
