package com.yanlisdefteri.app.processing.intake

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.processing.work.ProcessingScheduler.Companion.PROCESSING_WORK
import com.yanlisdefteri.app.processing.work.WorkTestEnvironment
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Paths
import java.util.concurrent.Executors

@RunWith(AndroidJUnit4::class)
class ImportServiceTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val environment = WorkTestEnvironment()
    private val resolver = environment.application.contentResolver
    private val directory by lazy { folder.newFolder("photos") }
    private val store by lazy { FakeIntakeStore(directory) }
    private val service by lazy { ImportService(resolver, store, environment.scheduler, Dispatchers.Unconfined) }

    private fun register(
        name: String,
        stream: () -> InputStream,
    ): Uri = contentUri(name).also { shadowOf(resolver).registerInputStreamSupplier(it) { stream() } }

    private fun nullStreamUri(): Uri {
        Robolectric.buildContentProvider(NullStreamProvider::class.java).create("test.null")
        return Uri.parse("content://test.null/image")
    }

    private fun registerImage(seed: Long): Uri = register("image$seed") { ByteArrayInputStream(imageBytes(seed)) }

    private fun startedRuns(): Int = environment.works(PROCESSING_WORK).size

    private fun files(): List<String> = directory.list().orEmpty().sorted()

    @Test
    fun contentAndFileImagesAreFullyCopiedInOrder() =
        runBlocking<Unit> {
            val source = folder.newFile("source.png").apply { writeBytes(imageBytes(2)) }

            val summary = service.importImages(listOf(registerImage(1), Uri.fromFile(source)), Subject.MATH)

            assertEquals(ImportSummary(listOf(1L, 2L), 0), summary)
            val call = store.enqueued.single()
            assertEquals(Subject.MATH, call.subject)
            assertEquals(null, call.replacesPhotoId)
            assertArrayEquals(imageBytes(1), call.files[0].readBytes())
            assertArrayEquals(imageBytes(2), call.files[1].readBytes())
            assertEquals(listOf("photo0.jpg", "photo1.jpg"), files())
            assertEquals(1, startedRuns())
        }

    @Test
    fun copyIsStreamedThroughATemporaryName() =
        runBlocking<Unit> {
            val bytes = imageBytes(1)
            val requested = mutableListOf<Int>()
            val seen = mutableSetOf<List<String>>()
            val image =
                register("large") {
                    ObservedStream(bytes) {
                        requested += it
                        seen += files()
                    }
                }

            service.importImages(listOf(image), null)

            assertTrue(requested.size > 2)
            assertTrue(requested.all { it <= DEFAULT_BUFFER_SIZE })
            assertEquals(setOf(listOf("photo0.jpg.part")), seen)
            assertEquals(listOf("photo0.jpg"), files())
        }

    @Test
    fun unreadableInputsAreCountedAndTheRestContinue() =
        runBlocking<Unit> {
            val broken =
                listOf(
                    register("empty") { ByteArrayInputStream(ByteArray(0)) },
                    register("text") { ByteArrayInputStream("görsel değil".toByteArray()) },
                    register("io") { ObservedStream(imageBytes(9)) { throw IOException("koptu") } },
                    register("security") { throw SecurityException("izin yok") },
                    register("missing") { ObservedStream(imageBytes(9)) { throw FileNotFoundException() } },
                    nullStreamUri(),
                    Uri.fromFile(File(folder.root, "yok.jpg")),
                )

            val summary = service.importImages(listOf(registerImage(1)) + broken + registerImage(2), null)

            assertEquals(ImportSummary(listOf(1L, 2L), broken.size), summary)
            val kept = store.enqueued.single().files
            assertArrayEquals(imageBytes(1), kept[0].readBytes())
            assertArrayEquals(imageBytes(2), kept[1].readBytes())
            assertEquals(kept.map { it.name }, files())
        }

    @Test
    fun fullDiskDeletesCopiesAndIsThrownInsteadOfCountedAsUnreadable() {
        Files.createSymbolicLink(File(directory, "photo1.jpg.part").toPath(), Paths.get("/dev/full"))
        val images = listOf(registerImage(1), registerImage(2))

        assertThrows(IOException::class.java) { runBlocking { service.importImages(images, null) } }

        assertTrue(files().isEmpty())
        assertTrue(store.enqueued.isEmpty())
        assertEquals(0, startedRuns())
    }

    @Test
    fun nothingReadableLeavesTheOldRecordAndStartsNothing() =
        runBlocking<Unit> {
            val summary = service.importImages(listOf(nullStreamUri()), null, replacesPhotoId = 7)

            assertEquals(ImportSummary(emptyList(), 1), summary)
            assertTrue(store.enqueued.isEmpty())
            assertTrue(files().isEmpty())
            assertEquals(0, startedRuns())
        }

    @Test
    fun severalImagesMayReplaceOnePhoto() =
        runBlocking<Unit> {
            service.importImages(listOf(registerImage(1), registerImage(2)), null, replacesPhotoId = 7)

            val call = store.enqueued.single()
            assertEquals(2, call.files.size)
            assertEquals(7L, call.replacesPhotoId)
            assertEquals(1, startedRuns())
        }

    @Test
    fun cancellationWhileCopyingDeletesEveryCopy() =
        runBlocking<Unit> {
            lateinit var job: Job
            var reads = 0
            val second = register("second") { ObservedStream(imageBytes(2)) { if (++reads == 2) job.cancel() } }
            val images = listOf(registerImage(1), second)
            job = launch(start = CoroutineStart.LAZY) { service.importImages(images, null) }

            job.join()

            assertTrue(job.isCancelled)
            assertEquals(2, reads)
            assertTrue(files().isEmpty())
            assertTrue(store.enqueued.isEmpty())
            assertEquals(0, startedRuns())
        }

    @Test
    fun cancellationAfterTheLastReadDoesNotEnqueue() =
        runBlocking<Unit> {
            lateinit var job: Job
            val bytes = imageBytes(1)
            var delivered = 0
            val image =
                register("last") {
                    ObservedStream(bytes) {
                        if (delivered >= bytes.size) job.cancel()
                        delivered += it
                    }
                }
            job = launch(start = CoroutineStart.LAZY) { service.importImages(listOf(image), null) }

            job.join()

            assertTrue(job.isCancelled)
            assertTrue(files().isEmpty())
            assertTrue(store.enqueued.isEmpty())
        }

    @Test
    fun cancellationDuringEnqueueDoesNotInterruptIt() =
        runBlocking<Unit> {
            val entered = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            store.onEnqueue = {
                entered.complete(Unit)
                gate.await()
            }
            val images = listOf(registerImage(1))
            val job = launch { service.importImages(images, null) }
            entered.await()

            job.cancel()
            gate.complete(Unit)
            job.join()

            assertTrue(job.isCancelled)
            assertEquals(1, store.enqueued.size)
            assertEquals(listOf("photo0.jpg"), files())
            assertEquals(1, startedRuns())
        }

    @Test
    fun enqueueFailureDeletesCopiesAndIsRethrown() {
        store.onEnqueue = { throw IllegalStateException("veritabanı") }
        val images = listOf(registerImage(1), registerImage(2))

        val error =
            assertThrows(IllegalStateException::class.java) {
                runBlocking { service.importImages(images, null) }
            }

        assertEquals("veritabanı", error.message)
        assertTrue(files().isEmpty())
        assertEquals(0, startedRuns())
    }

    @Test
    fun workRunsOnTheGivenDispatcher() {
        val executor = Executors.newSingleThreadExecutor { Thread(it, "import-io") }
        val threads = mutableSetOf<String>()
        val record = { threads += Thread.currentThread().name.substringBefore(" @") }
        executor.asCoroutineDispatcher().use { dispatcher ->
            val service = ImportService(resolver, store, environment.scheduler, dispatcher)
            store.onEnqueue = { record() }
            store.onRequeue = { record() }
            val image = register("image") { ObservedStream(imageBytes(1)) { record() } }

            runBlocking {
                service.importImages(listOf(image), null)
                service.retry(1)
                service.forceProcess(2)
            }
        }

        assertEquals(setOf("import-io"), threads)
    }

    @Test
    fun forceProcessRequeuesAsForcedAndStartsWork() =
        runBlocking<Unit> {
            service.forceProcess(5)

            assertEquals(listOf(5L), store.forced)
            assertTrue(store.requeued.isEmpty())
            assertEquals(1, startedRuns())
        }

    @Test
    fun retryRequeuesAndStartsWork() =
        runBlocking<Unit> {
            service.retry(6)

            assertEquals(listOf(6L), store.requeued)
            assertTrue(store.forced.isEmpty())
            assertEquals(1, startedRuns())
        }

    @Test
    fun cancellationDuringRequeueStillStartsWork() =
        runBlocking<Unit> {
            val entered = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            store.onRequeue = {
                entered.complete(Unit)
                gate.await()
            }
            val job = launch { service.retry(6) }
            entered.await()

            job.cancel()
            gate.complete(Unit)
            job.join()

            assertEquals(listOf(6L), store.requeued)
            assertEquals(1, startedRuns())
        }

    @Test
    fun requeueFailureStartsNothing() {
        store.onRequeue = { throw IllegalStateException("veritabanı") }

        assertThrows(IllegalStateException::class.java) { runBlocking { service.forceProcess(5) } }

        assertEquals(0, startedRuns())
        assertFalse(store.forced.contains(5L))
    }
}
