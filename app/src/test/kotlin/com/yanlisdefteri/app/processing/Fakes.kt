package com.yanlisdefteri.app.processing

import androidx.test.core.app.ApplicationProvider
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.core.ai.AiQuestion
import com.yanlisdefteri.core.ai.CorrectionCheck
import com.yanlisdefteri.core.ai.EditCommands
import com.yanlisdefteri.core.ai.PhotoAnalysis
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.QuestionKind
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.model.TagField
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.ProcessingStep
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.queue.NewPhoto
import com.yanlisdefteri.data.queue.PhotoQueueRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File

/** Porttan sızan gerçek bir TimeoutCancellationException üretir. */
suspend fun leakedTimeout(): CancellationException =
    try {
        withTimeout(1) { awaitCancellation() }
    } catch (e: TimeoutCancellationException) {
        e
    }

fun box(
    left: Double,
    top: Double,
    right: Double,
    bottom: Double,
) = NormRect(left, top, right, bottom)

fun aiQuestion(
    main: Boolean = true,
    box: NormRect? = box(0.1, 0.1, 0.9, 0.5),
    subject: Subject? = Subject.MATH,
    topicId: String? = "mat.uslu-ifadeler",
    number: Int? = 4,
    confidence: Map<TagField, Int> = TagField.entries.associateWith { 90 },
    complete: Boolean = true,
) = AiQuestion(
    main = main,
    number = number,
    box = box,
    complete = complete,
    missing = null,
    visibleOptions = emptyList(),
    subject = subject,
    topicId = topicId,
    kind = QuestionKind.TEXT,
    difficulty = Difficulty.MEDIUM,
    confidence = confidence,
)

fun analysis(
    vararg questions: AiQuestion = arrayOf(aiQuestion()),
    commands: EditCommands = EditCommands(),
    retake: RetakeReason? = null,
) = VisionOutcome.Success(PhotoAnalysis(questions.toList(), commands, retake))

val checkOk = VisionOutcome.Success(CorrectionCheck(true, EditCommands()))

/** Gerçek kuyruğun önüne zamanlama ve hata kancaları koyar. */
class HookedQueue(
    private val real: PhotoQueueRepository,
) : PhotoQueueRepository by real {
    val steps = mutableListOf<ProcessingStep>()
    val completeCalls = mutableListOf<String>()
    var onRecover: suspend () -> Unit = {}
    var onClaimed: suspend () -> Unit = {}
    var onComplete: suspend (String) -> Unit = {}
    var afterComplete: suspend () -> Unit = {}
    var onUnnotified: suspend () -> Unit = {}

    override suspend fun recoverInterrupted() {
        onRecover()
        real.recoverInterrupted()
    }

    override suspend fun claimNext(): PhotoEntity? = real.claimNext()?.also { onClaimed() }

    override suspend fun updateStep(
        photoId: String,
        step: ProcessingStep,
    ) {
        steps += step
        real.updateStep(photoId, step)
    }

    override suspend fun complete(
        photoId: String,
        questions: List<NewQuestion>,
    ): List<String> {
        onComplete(photoId)
        completeCalls += photoId
        return real.complete(photoId, questions).also { afterComplete() }
    }

    override suspend fun unnotified() =
        run {
            onUnnotified()
            real.unnotified()
        }
}

class FakeEditor(
    private val files: FileStore,
) : PhotoEditor {
    val opened = mutableListOf<String>()
    val rendered = mutableListOf<EditRecipe>()
    val regionTurns = mutableListOf<Int>()
    var openSessions = 0
    var openRenders = 0
    var maxOpenRenders = 0
    var inspection: suspend (PhotoEntity) -> RetakeReason? = { null }
    var turns = 0
    var frames = listOf(box(0.0, 0.0, 1.0, 0.5))
    var beforeRender: suspend (PhotoEntity, EditRecipe) -> Unit = { _, _ -> }
    var checkImage: suspend () -> ByteArray = { byteArrayOf(2) }
    var hash: (PhotoEntity, EditRecipe) -> ByteArray = { photo, _ -> photo.id.toByteArray() }

    override suspend fun open(photo: PhotoEntity): PhotoSession {
        opened += photo.id
        openSessions++
        return Session(photo)
    }

    private inner class Session(
        private val photo: PhotoEntity,
    ) : PhotoSession {
        override suspend fun inspect(): RetakeReason? = inspection(photo)

        override suspend fun quarterTurns(): Int = turns

        override suspend fun regions(turns: Int): List<NormRect> {
            regionTurns += turns
            return frames
        }

        override suspend fun analysisJpeg(): ByteArray = byteArrayOf(1)

        override suspend fun render(recipe: EditRecipe): RenderedQuestion {
            beforeRender(photo, recipe)
            rendered += recipe
            openRenders++
            maxOpenRenders = maxOf(maxOpenRenders, openRenders)
            return Rendered(photo, recipe)
        }

        override fun close() {
            openSessions--
        }
    }

    private inner class Rendered(
        private val photo: PhotoEntity,
        private val recipe: EditRecipe,
    ) : RenderedQuestion {
        override suspend fun checkJpeg(): ByteArray = checkImage()

        override suspend fun save(): QuestionImage =
            QuestionImage(
                recipe = recipe,
                imageFile = files.write(StoreFolder.QUESTIONS, "png") { it.write(1) },
                thumbFile = files.write(StoreFolder.THUMBS, "jpg") { it.write(1) },
                widthPx = 100,
                heightPx = 50,
                textHeightPx = 20.0,
                sourceDpi = 200,
                hasColor = false,
                lowQuality = false,
                contentHash = hash(photo, recipe),
            )

        override fun close() {
            openRenders--
        }
    }
}

class FakeVision : VisionAssistant {
    var analyzeCalls = 0
    var checkCalls = 0
    val analyses = ArrayDeque<VisionOutcome<PhotoAnalysis>>()
    val checks = ArrayDeque<VisionOutcome<CorrectionCheck>>()
    var fallback: VisionOutcome<PhotoAnalysis> = analysis()
    var checkFallback: VisionOutcome<CorrectionCheck> = checkOk
    var onAnalyze: suspend () -> Unit = {}
    var onCheck: suspend () -> Unit = {}
    var byImage: (ByteArray) -> VisionOutcome<PhotoAnalysis>? = { null }

    override suspend fun analyze(jpeg: ByteArray): VisionOutcome<PhotoAnalysis> {
        analyzeCalls++
        onAnalyze()
        return byImage(jpeg) ?: analyses.removeFirstOrNull() ?: fallback
    }

    override suspend fun check(jpeg: ByteArray): VisionOutcome<CorrectionCheck> {
        checkCalls++
        onCheck()
        return checks.removeFirstOrNull() ?: checkFallback
    }
}

class MemoryLabelCursor : LabelCursor {
    override var lastSkippedId: String? = null
}

/** Uygulamanın gerçek veri katmanı (Robolectric Room) ve sahte görüntü ile yapay zekâ. */
class Harness {
    val application: YanlisDefteriApplication = ApplicationProvider.getApplicationContext()

    init {
        runBlocking { application.startup.join() }
    }

    val data = application.container.data
    val queue = HookedQueue(data.photoQueue)
    val editor = FakeEditor(data.files)
    val vision = FakeVision()
    val problems: LabelProblemStore = PreferencesLabelProblemStore(application)
    var similarity: (ByteArray, ByteArray) -> Double = { a, b -> if (a.contentEquals(b)) 1.0 else 0.0 }

    fun steps() =
        ProcessingSteps(queue, data.questions, data.files, editor, vision, problems) { a, b ->
            similarity(a, b)
        }

    suspend fun run() = QueueRunner(steps()).run()

    suspend fun add(
        count: Int = 1,
        regions: List<NormRect>? = null,
        subject: Subject? = null,
        regionTurns: Int? = null,
    ): List<String> =
        queue.enqueue(
            List(count) {
                val file = data.files.write(StoreFolder.ORIGINALS, "jpg") { output -> output.write(1) }
                NewPhoto(file, PhotoSource.CAMERA, subjectHint = subject, regions = regions, regionTurns = regionTurns)
            },
        )

    /** "Yine de kaydet" denmiş fotoğraf. */
    suspend fun addForced(): String {
        val id = add().single()
        queue.claimNext()
        queue.markRetake(id, RetakeReason.Blurry)
        check(queue.forceKeep(id))
        return id
    }

    suspend fun batch() = checkNotNull(queue.observeCurrent().first())

    suspend fun photo(id: String): PhotoEntity = queue.observePhotos(batch().batchId).first().single { it.id == id }

    suspend fun questions(): List<QuestionEntity> = data.questions.observeBatch(batch().batchId).first()

    fun storedFiles(): List<String> =
        listOf("questions", "thumbs").flatMap { File(application.filesDir, it).list().orEmpty().toList() }
}
