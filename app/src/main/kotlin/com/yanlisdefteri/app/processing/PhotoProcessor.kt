package com.yanlisdefteri.app.processing

import com.yanlisdefteri.core.ai.PhotoAnalysis
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.ProcessingStep
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.question.AiTags
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.question.QuestionRepository
import com.yanlisdefteri.data.queue.PhotoQueueRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.logging.Level
import java.util.logging.Logger

private const val DUPLICATE_THRESHOLD = 0.1

private sealed interface Advice {
    data class Analyzed(
        val analysis: PhotoAnalysis,
    ) : Advice

    data object LabelLater : Advice

    data object LabelsOff : Advice
}

/** İşlem hattının dışarıya bağlı parçaları. */
@Suppress("LongParameterList") // Hattın tek kurulum noktası; testler her parçayı ayrı verir.
class ProcessingSteps(
    val queue: PhotoQueueRepository,
    val questions: QuestionRepository,
    val files: FileStore,
    val editor: PhotoEditor,
    val vision: VisionAssistant,
    val problems: LabelProblemStore,
    val similarity: (ByteArray, ByteArray) -> Double,
)

/** Tek fotoğrafı sonuca bağlar; [circuit] koşu boyunca ortaktır. */
internal class PhotoProcessor(
    private val steps: ProcessingSteps,
    private val circuit: VisionCircuit,
) {
    private val logger = Logger.getLogger(PhotoProcessor::class.java.name)
    private val queue = steps.queue
    private val renderer = QuestionRenderer(steps, circuit)

    suspend fun process(photo: PhotoEntity) {
        queue.updateStep(photo.id, ProcessingStep.MEASURING)
        steps.editor.open(photo).use { session ->
            val issue = session.inspect()
            if (issue != null && !photo.mustKeep) {
                retake(photo, issue)
            } else {
                analyzeAndSave(photo, session)
            }
        }
    }

    private suspend fun analyzeAndSave(
        photo: PhotoEntity,
        session: PhotoSession,
    ) {
        val advice = advise(photo, session)
        val analysis = (advice as? Advice.Analyzed)?.analysis
        val reason = analysis?.blockingRetake
        if (reason != null && !photo.mustKeep) {
            retake(photo, reason)
            return
        }
        queue.updateStep(photo.id, ProcessingStep.CROPPING)
        val plan = planQuestions(session, photo, analysis)
        if (plan.isEmpty()) {
            retake(photo, RetakeReason.NoQuestion)
        } else {
            save(photo, session, plan, advice)
        }
    }

    private suspend fun advise(
        photo: PhotoEntity,
        session: PhotoSession,
    ): Advice {
        if (circuit.isOpen) return Advice.LabelLater
        queue.updateStep(photo.id, ProcessingStep.ANALYZING)
        val generation = steps.problems.generation
        val outcome = steps.vision.analyze(session.analysisJpeg())
        steps.problems.record(outcome, generation)
        circuit.record(outcome)
        return when (outcome) {
            is VisionOutcome.Success -> Advice.Analyzed(outcome.value)
            VisionOutcome.NotConfigured -> Advice.LabelsOff
            else -> Advice.LabelLater
        }
    }

    private suspend fun retake(
        photo: PhotoEntity,
        reason: RetakeReason,
    ) = withContext(NonCancellable) { queue.markRetake(photo.id, reason) }

    private suspend fun save(
        photo: PhotoEntity,
        session: PhotoSession,
        plan: List<PlannedQuestion>,
        advice: Advice,
    ) {
        val written = WrittenImages(steps.files)
        var kept = false
        try {
            val questions =
                plan.map { planned ->
                    val image = renderer.produce(photo, session, planned.recipe, advice is Advice.Analyzed, written)
                    newQuestion(image, planned, advice)
                }
            queue.updateStep(photo.id, ProcessingStep.SAVING)
            currentCoroutineContext().ensureActive()
            val ids = complete(photo, questions) { kept = it }
            markDuplicates(ids, questions)
        } finally {
            if (!kept) written.discardAll()
        }
    }

    private fun newQuestion(
        image: QuestionImage,
        planned: PlannedQuestion,
        advice: Advice,
    ): NewQuestion {
        val tagState =
            when {
                planned.question != null -> TagState.DONE
                advice == Advice.LabelsOff -> TagState.OFF
                else -> TagState.PENDING
            }
        val tags = planned.question?.toTags(planned.check) ?: AiTags()
        // Yanıt gelmiş ama eşleşmemiş soru PENDING olsa da Sonuçlar'da onay bekler.
        return NewQuestion(image, tags, tagState, saved = advice == Advice.LabelLater)
    }

    /** [keep] dosyaları bir kayıt sahiplendiyse doğru alır. */
    private suspend fun complete(
        photo: PhotoEntity,
        questions: List<NewQuestion>,
        keep: (Boolean) -> Unit,
    ): List<String> =
        withContext(NonCancellable) {
            var returned = false
            try {
                queue.complete(photo.id, questions).also {
                    keep(it.isNotEmpty())
                    returned = true
                }
            } finally {
                // Kayıt yazıldıktan sonraki hata, kaydın gösterdiği dosyaları sildirmemeli.
                if (!returned) {
                    keep(true)
                    keep(isDone(photo))
                }
            }
        }

    private suspend fun isDone(photo: PhotoEntity): Boolean =
        queue.observePhotos(photo.batchId).first().any { it.id == photo.id && it.state == PhotoState.DONE }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun markDuplicates(
        ids: List<String>,
        questions: List<NewQuestion>,
    ) {
        ids.zip(questions).forEach { (id, question) ->
            try {
                val hash = question.image.contentHash
                steps.questions
                    .findSimilar(hash, id, DUPLICATE_THRESHOLD, steps.similarity)
                    ?.let { steps.questions.markDuplicate(id, it.question.id) }
            } catch (e: Exception) {
                ensureActiveOrCleanUp()
                logger.log(Level.WARNING, "Soru $id için benzer soru aranamadı", e)
            }
        }
    }
}
