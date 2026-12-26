package com.yanlisdefteri.app.processing.intake

import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.processing.work.ProcessingScheduler
import com.yanlisdefteri.app.processing.work.ProcessingScheduler.Companion.PROCESSING_WORK
import com.yanlisdefteri.app.processing.work.WorkTestEnvironment
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.files.InsufficientSpaceException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.Executors

@RunWith(AndroidJUnit4::class)
class ImportServiceTest {
    private val environment = WorkTestEnvironment()
    private val harness = environment.harness
    private val application = environment.application
    private val resolver = application.contentResolver
    private val intake = HookedIntake(harness.queue)
    private val service = service(harness.data.files)
    private val directory = File(application.filesDir, "originals")

    private fun service(files: FileStore) = ImportService(resolver, files, intake, environment.scheduler, Dispatchers.Unconfined)

    private fun serviceWithBrokenScheduler(): ImportService {
        val scheduler = ProcessingScheduler({ error("WorkManager yok") }, harness.queue, harness.data.questions)
        return ImportService(resolver, harness.data.files, intake, scheduler, Dispatchers.Unconfined)
    }

    private suspend fun failedPhoto(): String {
        val id = harness.add().single()
        repeat(3) {
            harness.queue.claimNext()
            harness.queue.fail(id)
        }
        return id
    }

    private suspend fun import(
        images: List<Uri>,
        subject: Subject? = null,
        replaces: String? = null,
    ) = service.importImages(images, subject, PhotoSource.GALLERY, replaces)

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

    private fun stored(path: String): ByteArray =
        harness.data.files
            .file(path)
            .readBytes()

    @Test
    fun imagesAreCopiedToTheStoreInOrderAndQueued() =
        runBlocking<Unit> {
            val source = File(application.cacheDir, "source.png").apply { writeBytes(imageBytes(2)) }

            val summary = import(listOf(registerImage(1), Uri.fromFile(source)), Subject.MATH)

            assertEquals(2, summary.photoIds.size)
            assertEquals(0, summary.unreadableCount)
            val queued = intake.enqueued.single()
            assertEquals(listOf(Subject.MATH, Subject.MATH), queued.map { it.subjectHint })
            assertEquals(setOf(PhotoSource.GALLERY), queued.map { it.source }.toSet())
            assertTrue(queued.all { it.originalFile.startsWith("originals/") })
            assertArrayEquals(imageBytes(1), stored(queued[0].originalFile))
            assertArrayEquals(imageBytes(2), stored(queued[1].originalFile))
            assertEquals(summary.photoIds[0], harness.photo(summary.photoIds[0]).id)
            assertEquals(1, startedRuns())
        }

    @Test
    fun extensionComesFromTheMimeType() =
        runBlocking<Unit> {
            shadowOf(MimeTypeMap.getSingleton()).addExtensionMimeTypeMapping("png", "image/png")
            Robolectric.buildContentProvider(PngProvider::class.java).create("test.png")
            val uri = Uri.parse("content://test.png/image")
            shadowOf(resolver).registerInputStreamSupplier(uri) { ByteArrayInputStream(imageBytes(1)) }

            import(listOf(uri))

            assertTrue(
                intake.enqueued
                    .single()
                    .single()
                    .originalFile
                    .endsWith(".png"),
            )
        }

    @Test
    fun copyIsStreamed() =
        runBlocking<Unit> {
            val requested = mutableListOf<Int>()
            val image = register("large") { ObservedStream(imageBytes(1)) { requested += it } }

            import(listOf(image))

            assertTrue(requested.size > 2)
            assertTrue(requested.all { it <= DEFAULT_BUFFER_SIZE })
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
                    Uri.fromFile(File(application.cacheDir, "yok.jpg")),
                )

            val summary = import(listOf(registerImage(1)) + broken + registerImage(2))

            assertEquals(2, summary.photoIds.size)
            assertEquals(broken.size, summary.unreadableCount)
            assertEquals(2, files().size)
        }

    @Test
    fun fullDiskDeletesCopiesAndIsThrown() {
        var writes = 0
        val full = FileStore(application.filesDir, application.cacheDir) { if (writes++ == 0) Long.MAX_VALUE else 0 }
        val images = listOf(registerImage(1), registerImage(2))

        assertThrows(InsufficientSpaceException::class.java) {
            runBlocking { service(full).importImages(images, null, PhotoSource.CAMERA) }
        }

        assertTrue(files().isEmpty())
        assertTrue(intake.enqueued.isEmpty())
        assertEquals(0, startedRuns())
    }

    @Test
    fun writeFailureIsThrownInsteadOfCountedAsUnreadable() {
        // Klasörün yerinde dosya olunca yazma tarafı hata verir.
        directory.writeText("dosya")

        assertThrows(IOException::class.java) { runBlocking { import(listOf(registerImage(1))) } }

        assertEquals(0, startedRuns())
    }

    @Test
    fun repeatedRequestReturnsTheFirstIdsAndLeavesNoOrphanFile() =
        runBlocking<Unit> {
            val images = listOf(registerImage(1), registerImage(2))
            val first = service.importImages(images, null, PhotoSource.SHARE, requestKey = "istek")
            val kept = files()

            val again = service.importImages(images + nullStreamUri(), null, PhotoSource.SHARE, requestKey = "istek")
            val unreadable = service.importImages(listOf(nullStreamUri()), null, PhotoSource.SHARE, requestKey = "istek")

            val repeated = ImportSummary(first.photoIds, unreadableCount = 0, alreadySaved = true)
            assertEquals(repeated, again)
            assertEquals(repeated, unreadable)
            assertEquals(2, kept.size)
            assertEquals(kept, files())
            assertArrayEquals(imageBytes(1), stored(harness.photo(first.photoIds[0]).originalFile))
            assertEquals(3, startedRuns())
        }

    @Test
    fun nothingReadableQueuesAndStartsNothing() =
        runBlocking<Unit> {
            val summary = import(listOf(nullStreamUri()), replaces = "eski")

            assertEquals(ImportSummary(emptyList(), 1), summary)
            assertTrue(intake.enqueued.isEmpty())
            assertEquals(0, startedRuns())
        }

    @Test
    fun severalImagesMayReplaceOnePhoto() =
        runBlocking<Unit> {
            import(listOf(registerImage(1), registerImage(2)), replaces = "eski")

            assertEquals(listOf("eski", "eski"), intake.enqueued.single().map { it.replacesPhotoId })
            assertEquals(1, startedRuns())
        }

    @Test
    fun cancellationWhileCopyingDeletesEveryCopy() =
        runBlocking<Unit> {
            lateinit var job: Job
            var reads = 0
            val second = register("second") { ObservedStream(imageBytes(2)) { if (++reads == 2) job.cancel() } }
            val images = listOf(registerImage(1), second)
            job = launch(start = CoroutineStart.LAZY) { import(images) }

            job.join()

            assertTrue(job.isCancelled)
            assertEquals(2, reads)
            assertTrue(files().isEmpty())
            assertTrue(intake.enqueued.isEmpty())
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
            job = launch(start = CoroutineStart.LAZY) { import(listOf(image)) }

            job.join()

            assertTrue(job.isCancelled)
            assertTrue(files().isEmpty())
            assertTrue(intake.enqueued.isEmpty())
        }

    @Test
    fun cancellationDuringEnqueueDoesNotInterruptIt() =
        runBlocking<Unit> {
            val entered = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            intake.onEnqueue = {
                entered.complete(Unit)
                gate.await()
            }
            val images = listOf(registerImage(1))
            val job = launch { import(images) }
            entered.await()

            job.cancel()
            gate.complete(Unit)
            job.join()

            assertTrue(job.isCancelled)
            assertEquals(1, intake.enqueued.size)
            assertEquals(1, files().size)
            assertEquals(1, startedRuns())
        }

    @Test
    fun enqueueFailureDeletesCopiesAndIsRethrown() {
        intake.onEnqueue = { throw IllegalStateException("veritabanı") }
        val images = listOf(registerImage(1), registerImage(2))

        val error = assertThrows(IllegalStateException::class.java) { runBlocking { import(images) } }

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
            val service = ImportService(resolver, harness.data.files, intake, environment.scheduler, dispatcher)
            intake.onEnqueue = { record() }
            intake.onRequeue = { record() }
            val image = register("image") { ObservedStream(imageBytes(1)) { record() } }

            runBlocking {
                service.importImages(listOf(image), null, PhotoSource.SHARE)
                service.retry("yok")
            }
        }

        assertEquals(setOf("import-io"), threads)
    }

    @Test
    fun requeueingStartsWorkOnlyWhenTheDataLayerAccepts() =
        runBlocking<Unit> {
            assertFalse(service.forceKeep("yok"))
            assertFalse(service.retry("yok"))
            assertFalse(service.reprocess("yok", null))
            assertEquals(0, startedRuns())

            // Başlayan iş ilk fotoğrafta tutulur; sıradaki kayıt QUEUED kalır.
            val held = CompletableDeferred<Unit>()
            environment.editor.beforeRender = { _, _ -> held.await() }
            val (retake, failed) = harness.add(2)
            harness.queue.claimNext()
            harness.queue.markRetake(retake, RetakeReason.Blurry)
            repeat(3) {
                harness.queue.claimNext()
                harness.queue.fail(failed)
            }

            assertTrue(service.forceKeep(retake))
            assertEquals(1, startedRuns())
            assertTrue(harness.photo(retake).forceKeep)
            assertTrue(service.retry(failed))
            assertEquals(PhotoState.QUEUED, harness.photo(failed).state)
            val region = listOf(NormRect(0.0, 0.0, 1.0, 0.5))
            assertTrue(service.reprocess(failed, region))
            assertEquals(region, harness.photo(failed).regions)
            assertEquals(3, startedRuns())
            held.complete(Unit)
        }

    @Test
    fun cancellationDuringRequeueStillStartsWork() =
        runBlocking<Unit> {
            val id = harness.add().single()
            repeat(3) {
                harness.queue.claimNext()
                harness.queue.fail(id)
            }
            val entered = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            intake.onRequeue = {
                entered.complete(Unit)
                gate.await()
            }
            val job = launch { service.retry(id) }
            entered.await()

            job.cancel()
            gate.complete(Unit)
            job.join()

            assertEquals(1, startedRuns())
            val batch = harness.queue.observeCurrent().first()
            assertEquals(null, batch?.finishedAt)
        }

    @Test
    fun runtimeFailuresOfTheSourceAreCountedAndTheRestContinue() =
        runBlocking<Unit> {
            Robolectric.buildContentProvider(ThrowingTypeProvider::class.java).create("test.type")
            val type = Uri.parse("content://test.type/image")
            shadowOf(resolver).registerInputStreamSupplier(type) { ByteArrayInputStream(imageBytes(3)) }
            val broken =
                listOf(
                    type,
                    register("open") { throw IllegalArgumentException("sağlayıcı") },
                    register("read") { ObservedStream(imageBytes(9)) { throw IllegalStateException("sağlayıcı") } },
                )

            val summary = import(broken + registerImage(1))

            assertEquals(1, summary.photoIds.size)
            assertEquals(broken.size, summary.unreadableCount)
            assertEquals(1, files().size)
        }

    @Test
    fun schedulerFailureAfterImportEnqueueIsNotThrown() =
        runBlocking<Unit> {
            val summary =
                serviceWithBrokenScheduler().importImages(listOf(registerImage(1)), null, PhotoSource.GALLERY)

            assertEquals(PhotoState.QUEUED, harness.photo(summary.photoIds.single()).state)
            assertEquals(1, files().size)
        }

    @Test
    fun schedulerFailureAfterForceKeepIsNotThrown() =
        runBlocking<Unit> {
            val id = harness.add().single()
            harness.queue.claimNext()
            harness.queue.markRetake(id, RetakeReason.Blurry)

            assertTrue(serviceWithBrokenScheduler().forceKeep(id))

            assertEquals(PhotoState.QUEUED, harness.photo(id).state)
            assertTrue(harness.photo(id).forceKeep)
        }

    @Test
    fun schedulerFailureAfterRetryIsNotThrown() =
        runBlocking<Unit> {
            val id = failedPhoto()

            assertTrue(serviceWithBrokenScheduler().retry(id))

            assertEquals(PhotoState.QUEUED, harness.photo(id).state)
        }

    @Test
    fun schedulerFailureAfterReprocessIsNotThrown() =
        runBlocking<Unit> {
            val id = failedPhoto()
            val region = listOf(NormRect(0.0, 0.0, 1.0, 0.5))

            assertTrue(serviceWithBrokenScheduler().reprocess(id, region))

            assertEquals(PhotoState.QUEUED, harness.photo(id).state)
            assertEquals(region, harness.photo(id).regions)
        }
}
