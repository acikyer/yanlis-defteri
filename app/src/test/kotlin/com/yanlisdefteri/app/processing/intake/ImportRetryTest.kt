package com.yanlisdefteri.app.processing.intake

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.processing.work.ProcessingScheduler.Companion.PROCESSING_WORK
import com.yanlisdefteri.app.processing.work.WorkTestEnvironment
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.queue.NewPhoto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

/** Aynı istek anahtarıyla tekrar ve kayıt sonrası temizlik. */
@RunWith(AndroidJUnit4::class)
class ImportRetryTest {
    private val environment = WorkTestEnvironment()
    private val harness = environment.harness
    private val application = environment.application
    private val resolver = application.contentResolver
    private val intake = HookedIntake(harness.queue)
    private val service = service(harness.data.files)
    private val directory = File(application.filesDir, "originals")

    private fun service(files: FileStore) = ImportService(resolver, files, intake, environment.scheduler, Dispatchers.Unconfined)

    private fun register(
        name: String,
        stream: () -> InputStream,
    ): Uri = contentUri(name).also { shadowOf(resolver).registerInputStreamSupplier(it) { stream() } }

    private fun nullStreamUri(): Uri {
        Robolectric.buildContentProvider(NullStreamProvider::class.java).create("test.null")
        return Uri.parse("content://test.null/image")
    }

    private fun registerImage(seed: Long): Uri = register("image$seed") { ByteArrayInputStream(imageBytes(seed)) }

    private fun original(): String = harness.data.files.write(StoreFolder.ORIGINALS, "jpg") { it.write(1) }

    private fun startedRuns(): Int = environment.works(PROCESSING_WORK).size

    private fun files(): List<String> = directory.list().orEmpty().sorted()

    @Test
    fun repeatAfterAPartialReadStillCountsTheUnsavedImage() =
        runBlocking<Unit> {
            val images = listOf(registerImage(1), nullStreamUri())
            val first = service.importImages(images, null, PhotoSource.SHARE, requestKey = "istek")

            val again = service.importImages(images, null, PhotoSource.SHARE, requestKey = "istek")

            assertEquals(1, first.photoIds.size)
            assertEquals(1, first.unreadableCount)
            assertEquals(false, first.alreadySaved)
            assertEquals(ImportSummary(first.photoIds, unreadableCount = 0, alreadySaved = true), again)
            assertEquals(first.photoIds, harness.queue.enqueue(emptyList(), "istek"))
            assertEquals(1, files().size)
        }

    @Test
    fun aPhotoDeletedSinceTheFirstCallIsNotCountedAsUnsaved() =
        runBlocking<Unit> {
            val images = listOf(registerImage(1), registerImage(2))
            // İlk kayıt işçi başlatılmadan yazılır; fotoğraf silinirken işleniyor olamaz.
            val first = harness.queue.enqueue(List(2) { NewPhoto(original(), PhotoSource.SHARE) }, "istek")
            assertTrue(harness.queue.discard(first[0]))

            val again = service.importImages(images, null, PhotoSource.SHARE, requestKey = "istek")

            assertEquals(ImportSummary(listOf(first[1]), unreadableCount = 0, alreadySaved = true), again)
            assertEquals(1, files().size)
        }

    @Test
    fun aRecordWrittenWhileCopyingIsReportedAsAlreadySaved() =
        runBlocking<Unit> {
            var winner = emptyList<String>()
            intake.onEnqueue = {
                // İlk çağrı ön kontroldür; yarışan kayıt kopyalamadan sonraki yazmanın önüne girer.
                if (intake.enqueued.size == 1) {
                    winner = harness.queue.enqueue(listOf(NewPhoto(original(), PhotoSource.SHARE)), "istek")
                }
            }
            val images = listOf(registerImage(1), registerImage(2))

            val summary = service.importImages(images, null, PhotoSource.SHARE, requestKey = "istek")

            assertEquals(1, winner.size)
            assertEquals(ImportSummary(winner, unreadableCount = 0, alreadySaved = true), summary)
            assertEquals(1, files().size)
        }

    @Test
    fun cleanupFailureAfterEnqueueStillReturnsTheIds() =
        runBlocking<Unit> {
            intake.onCleanup = { throw IOException("silinemedi") }

            val summary =
                service.importImages(listOf(registerImage(1)), null, PhotoSource.SHARE, requestKey = "istek")

            assertEquals(harness.queue.enqueue(emptyList(), "istek"), summary.photoIds)
            assertEquals(1, summary.photoIds.size)
            assertEquals(0, summary.unreadableCount)
            assertEquals(1, files().size)
            assertEquals(1, startedRuns())
        }

    @Test
    fun cancellationAndErrorFromCleanupAreNotSwallowed() {
        val failures = listOf(CancellationException("iptal"), AssertionError("hata"))

        failures.forEachIndexed { index, failure ->
            intake.onCleanup = { throw failure }

            val thrown =
                assertThrows(Throwable::class.java) {
                    runBlocking {
                        service.importImages(listOf(registerImage(1)), null, PhotoSource.SHARE, requestKey = "k$index")
                    }
                }

            assertEquals(failure.javaClass, thrown.javaClass)
        }
    }

    @Test
    fun repeatedRequestSucceedsOnAFullDiskWithoutCopying() =
        runBlocking<Unit> {
            var opened = 0
            val image =
                register("counted") {
                    opened++
                    ByteArrayInputStream(imageBytes(1))
                }
            val first = service.importImages(listOf(image), null, PhotoSource.SHARE, requestKey = "istek")
            val openedOnce = opened
            val full = FileStore(application.filesDir, application.cacheDir) { 0 }

            val again = service(full).importImages(listOf(image), null, PhotoSource.SHARE, requestKey = "istek")

            assertEquals(first.copy(alreadySaved = true), again)
            assertEquals(openedOnce, opened)
            assertEquals(1, files().size)
            assertEquals(2, startedRuns())
        }

    @Test
    fun aRetakeSentTwiceWithOneKeyIsStoredOnce() =
        runBlocking<Unit> {
            val old = harness.add().single()
            harness.queue.claimNext()
            harness.queue.markRetake(old, RetakeReason.Blurry)
            val before = files().size
            val images = listOf(registerImage(1))

            val first = service.importImages(images, null, PhotoSource.CAMERA, old, requestKey = "cekim")
            val again = service.importImages(images, null, PhotoSource.CAMERA, old, requestKey = "cekim")

            assertEquals(first.copy(alreadySaved = true), again)
            assertEquals(first.photoIds, harness.queue.enqueue(emptyList(), "cekim"))
            assertEquals(old, harness.photo(first.photoIds.single()).replacesPhotoId)
            assertEquals(before + 1, files().size)
        }
}
