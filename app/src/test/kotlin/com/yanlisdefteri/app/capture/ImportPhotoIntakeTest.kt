package com.yanlisdefteri.app.capture

import android.app.Application
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkManager
import com.yanlisdefteri.app.processing.ProcessingContainer
import com.yanlisdefteri.app.processing.work.ProcessingScheduler.Companion.PROCESSING_WORK
import com.yanlisdefteri.app.testing.StoredNotebook
import com.yanlisdefteri.app.testing.await
import com.yanlisdefteri.app.testing.drawnPhoto
import com.yanlisdefteri.app.testing.initQuietWorkManager
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.PhotoSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ImportPhotoIntakeTest {
    private val application: Application = ApplicationProvider.getApplicationContext()
    private val stored = StoredNotebook()
    private val processing =
        ProcessingContainer(application, stored.data, { error("Alım görüntü motorunu kurmamalı") }, emptyFlow(), false)
    private val ledger = File(application.filesDir, "capture/test-keys-${UUID.randomUUID()}")

    init {
        initQuietWorkManager(application)
    }

    private fun intake(file: File = ledger) = ImportPhotoIntake({ processing.importService }, file)

    private fun image(number: Int = 1): Uri = Uri.fromFile(drawnPhoto(number))

    private fun photos(): List<PhotoEntity> {
        val batch =
            stored.data.photoQueue
                .observeCurrent()
                .await { true } ?: return emptyList()
        return stored.data.photoQueue
            .observePhotos(batch.batchId)
            .await { true }
    }

    private suspend fun PhotoIntake.shot(
        key: String?,
        number: Int = 1,
    ) = add(listOf(image(number)), PhotoSource.CAMERA, requestKey = key)

    @Test
    fun sourceSubjectAndReplacementReachTheStoredPhoto() =
        runBlocking<Unit> {
            PhotoSource.entries.forEach { source ->
                intake().add(listOf(image()), source, Subject.MATH, replacesPhotoId = "eski-$source")
            }

            val rows = photos()

            assertEquals(PhotoSource.entries.toList(), rows.map { it.source })
            assertEquals(List(4) { Subject.MATH }, rows.map { it.subjectHint })
            assertEquals(PhotoSource.entries.map { "eski-$it" }, rows.map { it.replacesPhotoId })
            val works = WorkManager.getInstance(application).getWorkInfosForUniqueWork(PROCESSING_WORK).get()
            assertFalse(works.isEmpty())
        }

    @Test
    fun sameKeyReturnsTheFirstSummaryWithoutASecondPhoto() =
        runBlocking<Unit> {
            val intake = intake()
            val images = listOf(image(1), Uri.fromFile(File(application.cacheDir, "yok.jpg")))

            val first = intake.add(images, PhotoSource.CAMERA, requestKey = "anahtar-1")
            val second = intake.add(images, PhotoSource.CAMERA, requestKey = "anahtar-1")

            assertEquals(1, first.unreadableCount)
            assertEquals(first, second)
            assertEquals(first.photoIds, photos().map { it.id })
        }

    @Test
    fun concurrentCallsWithOneKeyMakeOnePhoto() =
        runBlocking<Unit> {
            val intake = intake()

            // Görsel bir kez çizilir; eşzamanlı yeniden yazılan dosya okunamaz görünür.
            val images = listOf(image())

            val results =
                coroutineScope {
                    List(8) {
                        async(Dispatchers.Default) { intake.add(images, PhotoSource.CAMERA, requestKey = "anahtar-2") }
                    }.awaitAll()
                }

            assertEquals(1, results.toSet().size)
            assertEquals(1, photos().size)
        }

    @Test
    fun keySurvivesANewInstance() =
        runBlocking<Unit> {
            val first = intake().shot("anahtar-3")

            val again = intake().shot("anahtar-3", number = 2)

            assertEquals(first, again)
            assertEquals(1, photos().size)
        }

    @Test
    fun callsWithoutKeyOrWithDifferentKeysAreSeparate() =
        runBlocking<Unit> {
            val intake = intake()

            intake.shot(null)
            intake.shot(null)
            intake.shot("a")
            intake.shot("b")

            assertEquals(4, photos().size)
        }

    @Test
    fun unreadableImageIsNotRememberedSoRetryReadsItAgain() =
        runBlocking<Unit> {
            val intake = intake()
            val file = File(application.cacheDir, "gec-gelen-${UUID.randomUUID()}.jpg")
            val images = listOf(Uri.fromFile(file))
            assertEquals(1, intake.add(images, PhotoSource.CAMERA, requestKey = "anahtar-4").unreadableCount)

            drawnPhoto(3).copyTo(file)

            assertEquals(1, intake.add(images, PhotoSource.CAMERA, requestKey = "anahtar-4").photoIds.size)
        }

    @Test
    fun unwritableKeyFileStillDeduplicatesInThisProcess() =
        runBlocking<Unit> {
            val blocker = File(application.cacheDir, "dosya-${UUID.randomUUID()}").apply { writeText("x") }
            val intake = intake(File(blocker, "anahtarlar"))

            val first = intake.shot("anahtar-5")

            assertEquals(first, intake.shot("anahtar-5"))
            assertEquals(1, photos().size)
        }

    @Test
    fun ledgerKeepsOnlyTheNewestEntriesAndSkipsBrokenLines() {
        val small = IntakeLedger(ledger, capacity = 2)
        small.put("a", IntakeSummary(listOf("1"), 0))
        ledger.appendText("bozuk satır\n")
        small.put("b", IntakeSummary(listOf("2", "3"), 1))
        small.put("c", IntakeSummary(listOf("4"), 0))

        assertNull(small.find("a"))
        assertEquals(IntakeSummary(listOf("2", "3"), 1), small.find("b"))
        assertEquals(2, ledger.readLines().size)
    }
}
