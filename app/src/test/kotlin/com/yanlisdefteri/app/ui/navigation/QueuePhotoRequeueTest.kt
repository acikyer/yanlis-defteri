package com.yanlisdefteri.app.ui.navigation

import com.yanlisdefteri.app.testing.StoredNotebook
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.queue.NewPhoto
import com.yanlisdefteri.imaging.ImagingEngine
import com.yanlisdefteri.imaging.OpenCvImagingEngine
import com.yanlisdefteri.imaging.PhotoInput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import nu.pattern.OpenCV
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.robolectric.RobolectricTestRunner

private val BOX = NormRect(0.1, 0.2, 0.9, 0.4)
private val BYTES = byteArrayOf(4, 5, 6)

@RunWith(RobolectricTestRunner::class)
class QueuePhotoRequeueTest {
    private val notebook = StoredNotebook()
    private val data = notebook.data
    private var started = 0
    private var startFails = false
    private var cancelOnStart: (() -> Unit)? = null
    private val reprocessed = mutableListOf<Pair<String, List<NormRect>>>()

    private fun requeue(imaging: ImagingEngine = LazyImagingEngine { error("çağrılmaz") }) =
        QueuePhotoRequeue(
            photoQueue = data.photoQueue,
            questions = data.questions,
            files = data.files,
            opener = { _, _ -> PhotoInput(Mat(40, 40, CvType.CV_8UC3), null) },
            imaging = imaging,
            requeue = { id, regions -> reprocessed.add(id to regions) },
            startProcessing = {
                check(!startFails) { "başlatılamadı" }
                cancelOnStart?.invoke()
                started++
            },
        )

    private suspend fun photo(): PhotoEntity {
        val original = data.files.write(StoreFolder.ORIGINALS, "png") { it.write(BYTES) }
        val entry = NewPhoto(original, PhotoSource.GALLERY, Subject.MATH)
        val id = data.photoQueue.enqueue(listOf(entry)).single()
        return checkNotNull(data.photoQueue.get(id))
    }

    private suspend fun photos(): List<PhotoEntity> {
        val batch = checkNotNull(data.photoQueue.observeCurrent().first())
        return data.photoQueue.observePhotos(batch.batchId).first()
    }

    private fun originals() =
        data.files
            .file("originals/x")
            .parentFile
            ?.list()
            .orEmpty()

    @Test
    fun addedRegionsBecomeANewPhotoWithItsOwnCopy() =
        runBlocking {
            val original = photo()

            requeue().addRegions(original.id, listOf(BOX))

            val added = photos().single { it.id != original.id }
            assertNotEquals(original.originalFile, added.originalFile)
            assertArrayEquals(BYTES, data.files.file(added.originalFile).readBytes())
            assertEquals(listOf(BOX), added.regions)
            assertEquals(PhotoSource.GALLERY, added.source)
            assertEquals(Subject.MATH, added.subjectHint)
            assertEquals(1, started)
        }

    @Test
    fun failureLeavesNeitherPhotoNorCopy() =
        runBlocking {
            val original = photo()
            startFails = true

            assertThrows(IllegalStateException::class.java) {
                runBlocking { requeue().addRegions(original.id, listOf(BOX)) }
            }
            assertThrows(IllegalStateException::class.java) {
                runBlocking { requeue().addRegions("yok", listOf(BOX)) }
            }

            assertEquals(listOf(original.id), photos().map { it.id })
            assertEquals(1, originals().size)
        }

    @Test
    fun cancellationDoesNotLeaveTheAdditionHalfDone() =
        runBlocking {
            val original = photo()
            val job = launch { requeue().addRegions(original.id, listOf(BOX)) }
            cancelOnStart = { job.cancel(CancellationException("ekran kapandı")) }
            yield()
            job.cancelAndJoin()

            assertEquals(2, photos().size)
            assertEquals(2, originals().size)
            assertEquals(1, started)
        }

    @Test
    fun framesDrawnInTheQuestionDirectionAreTurnedBackForProcessing() =
        runBlocking {
            OpenCV.loadLocally()
            val engine = OpenCvImagingEngine { }
            val detected = 1
            val imaging =
                object : ImagingEngine by engine {
                    override fun detectQuarterTurns(photo: PhotoInput) = detected
                }
            notebook.addQuestions()
            val question =
                data.questions
                    .observeByStatus(QuestionStatus.SAVED)
                    .first()
                    .single()

            requeue(imaging).addRegions(question.photoId, listOf(BOX))

            val regions = checkNotNull(photos().single { it.id != question.photoId }.regions).single()
            // Soru dönmemiş, motor bir çeyrek dönüş görüyor.
            assertEquals(0.6, regions.left, 1e-9)
            assertEquals(0.1, regions.top, 1e-9)
            assertEquals(0.8, regions.right, 1e-9)
            assertEquals(0.9, regions.bottom, 1e-9)
        }

    @Test
    fun reprocessGoesToTheImportService() =
        runBlocking {
            assertTrue(requeue().reprocess("7", listOf(BOX)))

            assertEquals(listOf("7" to listOf(BOX)), reprocessed)
        }
}
