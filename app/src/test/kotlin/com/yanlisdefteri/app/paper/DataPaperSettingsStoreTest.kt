package com.yanlisdefteri.app.paper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import com.yanlisdefteri.app.testing.SyntheticQuestion
import com.yanlisdefteri.app.testing.TestNotebook
import com.yanlisdefteri.app.testing.syntheticImage
import com.yanlisdefteri.app.testing.testClock
import com.yanlisdefteri.app.testing.testCurriculum
import com.yanlisdefteri.app.testing.testDirectory
import com.yanlisdefteri.app.ui.paper.paperDependencies
import com.yanlisdefteri.core.sheet.SheetLayout
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.settings.SettingsRepository
import com.yanlisdefteri.data.settings.SheetPreferences
import com.yanlisdefteri.data.settings.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class DataPaperSettingsStoreTest {
    private val notebook = TestNotebook()
    private val data = notebook.data
    private val picks = File(testDirectory(), "picks")

    private fun open(repository: SettingsRepository = data.settings) =
        DataPaperSettingsStore(repository, data.files, picks, notebook.context.contentResolver, Dispatchers.Unconfined)

    private suspend fun preferences() =
        data.settings.settings
            .first()
            .preferences.sheet

    private suspend fun change(transform: (SheetPreferences) -> SheetPreferences) =
        data.settings.updatePreferences { it.copy(sheet = transform(it.sheet)) }

    private suspend fun DataPaperSettingsStore.import(
        width: Int = 50,
        height: Int = 40,
    ): File = checkNotNull(importLogo(Uri.fromFile(syntheticImage("L", width, height))))

    private suspend fun DataPaperSettingsStore.stored(): File = checkNotNull(settings.first().logo)

    @Test
    fun everyFieldSurvivesANewStore() =
        runBlocking {
            val store = open()
            store.setLayout(SheetLayout.CUTOUT)
            store.setShowQrCode(false)
            val saved =
                PaperSettings(
                    layout = SheetLayout.CUTOUT,
                    customTitle = "İki\nsatır = ğüş",
                    logo = store.import(),
                    showDate = false,
                    showName = false,
                    showPageNumber = false,
                    showSource = false,
                    showQrCode = false,
                    gapMm = 10,
                    marginMm = 20,
                )
            store.save(saved)

            val restored = open().settings.first()

            assertEquals(saved.copy(logo = restored.logo), restored)
            assertTrue(preferences().logoFile.orEmpty().startsWith("logo/"))
            assertTrue(requireNotNull(restored.logo).isFile)
            assertTrue(picks.list().orEmpty().isEmpty())
        }

    @Test
    fun savingTouchesOnlyTheScreensFields() =
        runBlocking {
            data.settings.updatePreferences { UserPreferences(dailyGoal = 25) }
            change { it.copy(showSubject = false, showTitle = false, showLogo = false, layout = SheetLayout.SOLUTION_SPACE) }
            // Ekran açıkken A4 ekranında değişen alanlar eski kopyayla ezilmemeli.
            val stale = PaperSettings(gapMm = 12)

            open().save(stale)

            val expected =
                SheetPreferences(
                    showSubject = false,
                    showTitle = false,
                    showLogo = false,
                    layout = SheetLayout.SOLUTION_SPACE,
                    gapMm = 12.0,
                )
            assertEquals(expected, preferences())
            assertEquals(
                25,
                data.settings.settings
                    .first()
                    .preferences.dailyGoal,
            )
        }

    @Test
    fun outOfRangeValuesAreShownInsideTheLimits() =
        runBlocking {
            change { it.copy(gapMm = 2.0, marginMm = 90.0) }

            val settings = open().settings.first()

            assertEquals(8 to 30, settings.gapMm to settings.marginMm)
        }

    @Test
    fun replacedLogoWaitsForOrphanRemoval() =
        runBlocking {
            notebook.save(listOf(SyntheticQuestion("Soru")))
            val store = open()
            store.save(PaperSettings(logo = store.import()))
            val first = store.stored()
            store.save(PaperSettings(logo = store.import(60, 60)))
            val kept = store.stored()
            assertTrue(first.exists())
            listOf(first, kept).forEach { assertTrue(it.setLastModified(1_000L)) }

            data.removeOrphanFiles()

            assertFalse(first.exists())
            assertTrue(kept.exists())
        }

    @Test
    fun savingKeepsOrRemovesTheStoredLogo() =
        runBlocking {
            val store = open()
            store.save(PaperSettings(logo = store.import()))
            val kept = store.stored()

            store.save(PaperSettings(logo = kept, showDate = false))
            assertEquals(kept, store.stored())
            store.save(PaperSettings())

            assertNull(preferences().logoFile)
        }

    @Test
    fun failedSaveKeepsTheOldLogoAndThePick() =
        runBlocking {
            var failing = false
            val repository =
                object : SettingsRepository by data.settings {
                    override suspend fun updatePreferences(change: (UserPreferences) -> UserPreferences) {
                        if (failing) throw IOException("yazılamadı")
                        data.settings.updatePreferences(change)
                    }
                }
            val store = open(repository)
            store.save(PaperSettings(logo = store.import()))
            val first = store.stored()
            val pick = store.import(60, 60)
            failing = true

            val failure = runCatching { store.save(PaperSettings(logo = pick)) }.exceptionOrNull()

            assertNotNull(failure)
            assertTrue(first.exists() && pick.exists())
            assertEquals(listOf(first.name), first.parentFile?.list()?.toList())
        }

    @Test
    fun unsavedPickSurvivesOrphanRemoval() =
        runBlocking {
            notebook.save(listOf(SyntheticQuestion("Soru")))
            val orphan = data.files.file(data.files.write(StoreFolder.LOGO, "png") { it.write(1) })
            assertTrue(orphan.setLastModified(1_000L))
            val store = paperDependencies(data, notebook.context, testClock, flowOf(testCurriculum)).settingsStore
            val pick =
                checkNotNull(store.importLogo(Uri.fromFile(syntheticImage("L", 50, 40))))
                    .apply { assertTrue(setLastModified(1_000L)) }

            data.removeOrphanFiles()
            assertFalse(orphan.exists())
            store.save(PaperSettings(logo = pick))

            assertTrue(checkNotNull(store.settings.first().logo).isFile)
        }

    @Test
    fun unsavedPicksAreSweptOnNextStartExceptTheNewest() =
        runBlocking {
            val store = open()
            val old = store.import().apply { assertTrue(setLastModified(1_000_000L)) }
            // Süreç ölünce geri gelen ayar ekranı bu seçimi hâlâ gösterebilir.
            val pending = store.import().apply { assertTrue(setLastModified(2_000_000L)) }

            open()

            assertFalse(old.exists())
            assertTrue(pending.exists())
        }

    @Test
    fun logoIsScaledDownToOneThousandPixels() =
        runBlocking {
            val logo = open().import(3000, 1500)

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(logo.path, bounds)
            assertEquals(1000 to 500, bounds.outWidth to bounds.outHeight)
        }

    @Test
    fun unreadableSourcesGiveNoLogoAndNoFile() =
        runBlocking {
            val text = File(testDirectory(), "not-image.txt").apply { writeText("metin") }
            val store = open()

            assertNull(store.importLogo(Uri.fromFile(text)))
            assertNull(store.importLogo(Uri.fromFile(File(text.parentFile, "yok.png"))))
            assertTrue(picks.list().orEmpty().isEmpty())
        }

    @Test
    fun thinLinesSurviveScalingDown() =
        runBlocking {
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
        runBlocking {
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
        return BitmapFactory.decodeFile(checkNotNull(open().importLogo(Uri.fromFile(file))).path)
    }
}
