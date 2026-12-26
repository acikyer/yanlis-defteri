package com.yanlisdefteri.app.paper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.testing.syntheticImage
import com.yanlisdefteri.app.testing.testDirectory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class FilePaperSettingsStoreTest {
    private val directory = testDirectory()
    private val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver

    private fun open() = FilePaperSettingsStore(directory, resolver, Dispatchers.Unconfined)

    private fun logos() = directory.listFiles { file -> file.name.startsWith("logo-") }.orEmpty().toList()

    private suspend fun FilePaperSettingsStore.import(
        width: Int,
        height: Int,
    ): File = checkNotNull(importLogo(Uri.fromFile(syntheticImage("L", width, height))))

    @Test
    fun everyFieldSurvivesANewProcess() =
        runTest {
            val store = open()
            val saved =
                PaperSettings(
                    template = PaperTemplate.CUT_CARDS,
                    customTitle = "İki\nsatır = ğüş",
                    logo = store.import(50, 40),
                    showDate = false,
                    showName = false,
                    showPageNumber = false,
                    showSource = false,
                    showQrCode = false,
                    gapMm = 5,
                    marginMm = 20,
                )
            store.save(saved)

            assertEquals(saved, open().settings.first())
        }

    @Test
    fun corruptFileFallsBackToDefaultsAndKeepsACopy() =
        runTest {
            val file = File(directory, "settings.properties")
            file.writeText("bozuk")
            val logo = File(directory, "logo-eski.png").apply { writeText("x") }

            assertEquals(PaperSettings(), open().settings.first())
            assertTrue(logo.exists())
            assertEquals("bozuk", File("${file.path}.corrupt").readText())
        }

    @Test
    fun logoIsScaledDownToOneThousandPixels() =
        runTest {
            val logo = open().import(3000, 1500)

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(logo.path, bounds)
            assertEquals(1000, bounds.outWidth)
            assertEquals(500, bounds.outHeight)
        }

    @Test
    fun unreadableSourcesGiveNoLogoAndNoFile() =
        runTest {
            val text = File(directory, "not-image.txt").apply { writeText("metin") }
            val store = open()

            assertNull(store.importLogo(Uri.fromFile(text)))
            assertNull(store.importLogo(Uri.fromFile(File(directory, "yok.png"))))
            assertTrue(logos().isEmpty())
        }

    @Test
    fun replacedLogoIsDeletedOnlyAfterSave() =
        runTest {
            val store = open()
            val first = store.import(50, 50)
            store.save(PaperSettings(logo = first))

            val second = store.import(60, 60)
            assertTrue(first.exists())
            store.save(PaperSettings(logo = second))
            assertFalse(first.exists())
            store.save(PaperSettings())
            assertFalse(second.exists())
        }

    @Test
    fun failedSaveKeepsTheOldLogo() =
        runTest {
            val store = open()
            val first = store.import(50, 50)
            store.save(PaperSettings(logo = first))
            // AtomicFile yeni içeriği ".new" dosyasına yazar; yerinde dolu klasör varsa yazamaz.
            assertTrue(File(directory, "settings.properties.new/engel").mkdirs())

            val failure = runCatching { store.save(PaperSettings()) }.exceptionOrNull()

            assertNotNull(failure)
            assertTrue(first.exists())
            assertEquals(first, store.settings.first().logo)
        }

    @Test
    fun unsavedLogosAreSweptOnNextStartExceptTheNewest() =
        runTest {
            val store = open()
            val kept = store.import(50, 50)
            store.save(PaperSettings(logo = kept))
            val old = store.import(60, 60).apply { assertTrue(setLastModified(1_000_000L)) }
            // Süreç ölünce geri gelen ayar ekranı bu seçimi hâlâ gösterebilir.
            val pending = store.import(70, 70).apply { assertTrue(setLastModified(2_000_000L)) }

            open()

            assertFalse(old.exists())
            assertEquals(setOf(kept, pending), logos().toSet())
        }

    @Test
    fun thinLinesSurviveScalingDown() =
        runTest {
            val bitmap = Bitmap.createBitmap(3000, 3000, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            // Biri tek, biri çift sütunda: piksel atlayan küçültme ikisinden birini siler.
            listOf(601, 1500).forEach { x -> for (y in 0 until 3000) bitmap.setPixel(x, y, Color.BLACK) }

            val logo = scaled(bitmap)

            listOf(200, 500).forEach { x ->
                listOf(1, 500, 998).forEach { y ->
                    val darkest = (x - 2..x + 2).minOf { Color.red(logo.getPixel(it, y)) }
                    assertTrue("$x,$y: $darkest", darkest < 200)
                }
            }
        }

    @Test
    fun transparentBackgroundDoesNotDarkenTheLogo() =
        runTest {
            val bitmap = Bitmap.createBitmap(2000, 2000, Bitmap.Config.ARGB_8888)
            for (y in 0 until 2000) bitmap.setPixel(1001, y, Color.RED)

            val logo = scaled(bitmap)

            val edge = logo.getPixel(500, 500)
            assertEquals(127.0, Color.alpha(edge).toDouble(), 2.0)
            assertEquals(255.0, Color.red(edge).toDouble(), 2.0)
            assertEquals(0, Color.alpha(logo.getPixel(10, 10)))
        }

    private suspend fun scaled(source: Bitmap): Bitmap {
        val file = File(testDirectory(), "kaynak.png")
        file.outputStream().use { source.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val logo = checkNotNull(open().importLogo(Uri.fromFile(file)))
        return BitmapFactory.decodeFile(logo.path)
    }
}
