package com.yanlisdefteri.data

import com.yanlisdefteri.core.sheet.SheetLayout
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.files.InsufficientSpaceException
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.settings.AesGcmKeyCipher
import com.yanlisdefteri.data.settings.DataStoreSettingsRepository
import com.yanlisdefteri.data.settings.KeyCipher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.security.InvalidKeyException
import java.security.UnrecoverableKeyException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

class SettingsAndFilesTest : DataTest() {
    private val settings get() = notebook.data.settings
    private val address = "https://ornek.invalid/v1"

    @Test
    fun defaultsAreEmptyAndSensible() =
        runBlocking {
            val initial = settings.settings.first()
            assertEquals("", initial.apiUrl)
            assertEquals("", initial.model)
            assertFalse(initial.hasApiKey)
            assertEquals(10, initial.preferences.dailyGoal)
            assertEquals(18 * 60, initial.preferences.reminderMinutes)
            assertEquals(SheetLayout.TWO_COLUMN, initial.preferences.sheet.layout)
            assertNull(settings.aiSettings())
        }

    @Test
    fun theKeyIsStoredEncryptedAndNeverPrinted() =
        runBlocking {
            settings.setConnection(" $address ", "model-a")
            settings.setApiKey(" gizli-anahtar-123 ")
            settings.updatePreferences { it.copy(dailyGoal = 15, lastTestName = "Test 3") }

            val current = settings.settings.first()
            assertTrue(current.hasApiKey)
            assertEquals(address, current.apiUrl)
            assertEquals(15, current.preferences.dailyGoal)
            assertFalse(current.toString().contains("gizli-anahtar") || current.toString().contains("ornek"))
            val ai = checkNotNull(settings.aiSettings())
            assertEquals("gizli-anahtar-123", ai.apiKey)
            assertFalse(ai.toString().contains("gizli-anahtar"))
            val stored = notebook.filesRoot.resolveSibling("settings.preferences_pb").readText()
            assertFalse(stored.contains("gizli-anahtar-123"))

            settings.setApiKey("")
            assertFalse(settings.settings.first().hasApiKey)
        }

    @Test
    fun aesGcmRoundTripsAndRejectsDamagedText() {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val cipher = AesGcmKeyCipher(discard = {}, key = { key })
        val encrypted = cipher.encrypt("anahtar-ğü")

        assertNotEquals(encrypted, cipher.encrypt("anahtar-ğü"))
        assertEquals("anahtar-ğü", cipher.decrypt(encrypted))
        assertNull(cipher.decrypt(encrypted.dropLast(4)))
        assertNull(cipher.decrypt("bozuk metin"))
        assertNull(cipher.decrypt(""))
        val other = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        assertNull(AesGcmKeyCipher(discard = {}, key = { other }).decrypt(encrypted))
    }

    @Test
    fun aBrokenKeystoreEntryIsReplacedOnceWhenEncrypting() {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        var broken = true
        var discarded = 0
        val load = { if (broken) throw UnrecoverableKeyException() else key }
        val cipher =
            AesGcmKeyCipher(
                discard = {
                    discarded++
                    broken = false
                },
                key = load,
            )

        assertNull(cipher.decrypt("AQID"))
        assertEquals(0, discarded)
        assertEquals("anahtar", cipher.decrypt(cipher.encrypt("anahtar")))
        assertEquals(1, discarded)

        var attempts = 0
        val stillBroken =
            AesGcmKeyCipher(discard = { attempts++ }, key = { throw UnrecoverableKeyException() })
        assertThrows(UnrecoverableKeyException::class.java) { stillBroken.encrypt("anahtar") }
        assertEquals(1, attempts)
    }

    @Test
    fun aKeyRejectedByTheCipherIsReplacedOnceWhenEncrypting() {
        val good = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        var key: SecretKey = SecretKeySpec(ByteArray(7), "AES")
        var discarded = 0
        val cipher =
            AesGcmKeyCipher(
                discard = {
                    discarded++
                    key = good
                },
                key = { key },
            )

        assertEquals("anahtar", cipher.decrypt(cipher.encrypt("anahtar")))
        assertEquals(1, discarded)

        var attempts = 0
        val stillBroken =
            AesGcmKeyCipher(discard = { attempts++ }, key = { SecretKeySpec(ByteArray(7), "AES") })
        assertThrows(InvalidKeyException::class.java) { stillBroken.encrypt("anahtar") }
        assertEquals(1, attempts)
    }

    @Test
    fun theKeyIsEncryptedOffTheCallingThread() {
        var encryptedOn: Thread? = null
        val cipher =
            object : KeyCipher by ReversingCipher {
                override fun encrypt(plain: String): String {
                    encryptedOn = Thread.currentThread()
                    return ReversingCipher.encrypt(plain)
                }
            }
        val repository = DataStoreSettingsRepository(notebook.preferences, cipher)

        runBlocking { repository.setApiKey("gizli") }

        assertNotEquals(Thread.currentThread(), checkNotNull(encryptedOn))
    }

    @Test
    fun aFailedWriteLeavesNoHalfFile() {
        assertThrows(IOException::class.java) {
            notebook.files.write(StoreFolder.QUESTIONS, "PNG") {
                it.write(1)
                throw IOException("disk")
            }
        }
        assertEquals(0, File(notebook.filesRoot, "questions").listFiles()?.size)
        val path = notebook.files.write(StoreFolder.QUESTIONS, "PNG") { it.write(1) }
        assertTrue(path.startsWith("questions/") && path.endsWith(".png"))
    }

    @Test
    fun lowSpaceAndPathsOutsideTheStoreAreRejected() {
        val full = FileStore(folder.newFolder(), folder.newFolder()) { 0L }
        assertThrows(InsufficientSpaceException::class.java) { full.write(StoreFolder.LOGO, "png") { it.write(1) } }
        listOf("../a", "originals/../a", "/etc/passwd", "originals/.gizli", "baska/a", "originals/a/b").forEach {
            assertThrows(it, IllegalArgumentException::class.java) { notebook.files.file(it) }
        }
    }

    @Test
    fun onlyOldUnreferencedFilesAreCleanedUp() =
        runBlocking {
            val question = checkNotNull(notebook.data.questions.get(notebook.addQuestions().single()))
            val logo = notebook.file(StoreFolder.LOGO)
            settings.updatePreferences { it.copy(sheet = it.sheet.copy(logoFile = logo)) }
            val orphan = notebook.file(StoreFolder.QUESTIONS)
            val fresh = notebook.file(StoreFolder.THUMBS)
            listOf(question.imageFile, logo, orphan).forEach {
                notebook.files.file(it).setLastModified(notebook.clock.millis() - 2 * 60 * 60 * 1000)
            }
            notebook.files.file(fresh).setLastModified(notebook.clock.millis())

            assertEquals(1, notebook.data.removeOrphanFiles())
            assertFalse(notebook.exists(orphan))
            assertTrue(listOf(question.imageFile, logo, fresh).all(notebook::exists))
        }

    @Test
    fun theProductionContainerStartsWithAnEmptyNotebook() =
        runBlocking {
            val container = DataContainer.create(notebook.context)

            assertFalse(
                container.settings.settings
                    .first()
                    .hasApiKey,
            )
            assertTrue(
                container.books
                    .observe()
                    .first()
                    .isEmpty(),
            )
            val sheets = container.files.sheetsCache
            assertTrue(sheets.isDirectory && sheets.startsWith(notebook.context.cacheDir))
        }
}
