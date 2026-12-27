package com.yanlisdefteri.app.integration

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.hasExtra
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.allOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val CONFIRM = "Yedekten geri yüklensin mi?"
private const val RESTORED = "Geri yüklendi"
private const val FAILED = "Geri yüklenemedi"
private const val BACKUP_NAME = "yanlis-defteri-2026-12-23.zip"

/** Yedek al ve geri yükle düğmeleri; yalnız sistemin dosya seçicisi sahtedir. */
@Suppress("TooManyFunctions") // Her test bir düğme ya da akıştır.
@RunWith(AndroidJUnit4::class)
class BackupAppTest {
    @get:Rule(order = 0)
    val keyStore = FakeAndroidKeyStore()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val app by lazy { RealApp(compose) }
    private val container get() = app.container
    private val file by lazy { File(app.application.cacheDir, "secici/$BACKUP_NAME").also { it.parentFile?.mkdirs() } }

    @Before
    fun setUp() = Intents.init()

    @After
    fun tearDown() {
        Intents.release()
        app.close()
    }

    private fun picked(uri: Uri) = Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(uri))

    private fun open() {
        intending(hasAction(Intent.ACTION_CREATE_DOCUMENT)).respondWith(picked(Uri.fromFile(file)))
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(picked(Uri.fromFile(file)))
        app.launch()
        app.openSettings()
    }

    private fun backUp() {
        app.click("Yedek al")
        app.waitFor("Yedek alındı")
        app.click("Tamam")
    }

    private fun ids() = runBlocking { container.data.questions.observeEntries().first() }.map { it.id }.toSet()

    private fun deleteAll() = runBlocking { container.data.questions.delete(ids().toList()) }

    private fun restore() {
        app.click("Yedekten geri yükle")
        app.waitFor(CONFIRM)
        app.click("Geri yükle")
    }

    @Test
    @Covers("AYR-09", "AYR-18")
    fun backupCreatesTheFileDatesItAndOkClosesTheResult() {
        app.seedNotebook()
        open()
        app.waitFor("Henüz yedek alınmadı")

        app.click("Yedek al")

        app.waitFor("Yedek alındı")
        intended(allOf(hasAction(Intent.ACTION_CREATE_DOCUMENT), hasExtra(Intent.EXTRA_TITLE, BACKUP_NAME)))
        val entries = unzip(file.readBytes())
        assertTrue(entries.keys.containsAll(listOf("header.json", "data.json", "settings.json", "manifest.json")))
        assertEquals(9, entries.keys.count { it.startsWith("files/") })

        app.click("Tamam")

        compose.onNodeWithText("Yedek alındı").assertDoesNotExist()
        app.waitFor("Son yedek 23 Aralık")
    }

    @Test
    @Covers("AYR-17")
    fun dismissingTheConfirmationKeepsTheNotebook() {
        app.seedNotebook()
        open()
        backUp()
        deleteAll()
        val before = container.dump()

        app.click("Yedekten geri yükle")
        app.waitFor(CONFIRM)
        app.click("Vazgeç")

        app.waitUntil { compose.onAllNodes(androidx.compose.ui.test.hasText(CONFIRM)).fetchSemanticsNodes().isEmpty() }
        assertEquals(before, container.dump())
        assertTrue(ids().isEmpty())
    }

    @Test
    @Covers("AKIS-26", "AYR-10", "AYR-16")
    fun backupDeleteRestoreBringsEverythingBackWithoutTheKey() {
        val seeded = app.seedNotebook()
        runBlocking {
            container.data.settings.setConnection("https://ornek.test/v1", FakeAiServer.MODEL)
            container.data.settings.setApiKey(FakeAiServer.KEY)
        }
        val before = container.dump(ignoreNames = true)
        open()
        backUp()
        unzip(file.readBytes()).forEach { (name, bytes) ->
            assertFalse("$name anahtarı içeriyor", String(bytes, Charsets.ISO_8859_1).contains(FakeAiServer.KEY))
        }
        deleteAll()
        assertNotEquals(before, container.dump(ignoreNames = true))

        app.click("Yedekten geri yükle")
        app.waitFor(CONFIRM)
        compose.onNodeWithText("Şu anki defterin silinir, yerine yedektekiler gelir.").assertExists()
        intended(hasAction(Intent.ACTION_OPEN_DOCUMENT))
        assertTrue(ids().isEmpty())
        app.click("Geri yükle")

        app.waitFor(RESTORED)
        assertEquals(before, container.dump(ignoreNames = true))
        assertEquals(seeded.toSet(), ids())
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

        app.waitFor(FAILED)
        app.waitFor(message)
        app.click("Tamam")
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
