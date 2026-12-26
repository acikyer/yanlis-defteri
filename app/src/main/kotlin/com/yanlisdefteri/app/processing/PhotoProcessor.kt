package com.yanlisdefteri.app.processing

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.util.logging.Level
import java.util.logging.Logger

private sealed interface Advice {
    data class Analyzed(
        val analysis: PhotoAnalysis,
    ) : Advice

    data object LabelLater : Advice

    data object LabelsOff : Advice
}

/** Tek fotoğrafı sonuca bağlar; [circuit] koşu boyunca ortaktır. */
internal class PhotoProcessor(
    private val queue: PhotoQueue,
    private val editor: PhotoEditor,
    private val vision: VisionAssistant,
    private val circuit: VisionCircuit,
) {
    private val logger = Logger.getLogger(PhotoProcessor::class.java.name)

    suspend fun process(photo: QueuedPhoto) {
        val inspection = editor.inspect(photo)
        if (inspection is Inspection.Unusable && !photo.forced) {
            retake(photo, inspection.reason)
            return
        }
        val advice = advise(photo)
        val analysis = (advice as? Advice.Analyzed)?.analysis
        val reason = analysis?.retake
        if (reason != null && !photo.forced) {
            retake(photo, reason)
            return
        }
        save(photo, analysis, labelsOff = advice == Advice.LabelsOff)
    }

    private suspend fun advise(photo: QueuedPhoto): Advice {
        if (circuit.isOpen) return Advice.LabelLater
        val outcome = vision.analyze(editor.preview(photo), photo.subjectHint)
        circuit.record(outcome)
        return when (outcome) {
            is VisionOutcome.Success -> Advice.Analyzed(outcome.value)
            VisionOutcome.NotConfigured -> Advice.LabelsOff
            else -> Advice.LabelLater
        }
    }

    private suspend fun retake(
        photo: QueuedPhoto,
        reason: RetakeReason,
    ) = withContext(NonCancellable) { queue.markRetake(photo.id, reason) }

    private suspend fun save(
        photo: QueuedPhoto,
        analysis: PhotoAnalysis?,
        labelsOff: Boolean,
    ) {
        val planned = analysis?.plan?.let { applyPlan(photo, it) }.orEmpty()
        val edited = planned.ifEmpty { editor.applyStandard(photo) }
        check(edited.isNotEmpty()) { "Düzenleme aracı soru üretmedi" }
        val questions =
            edited.mapIndexed { index, question ->
                ProcessedQuestion(question.imagePath, analysis?.labels?.getOrNull(index), lowQuality = photo.forced)
            }
        val labelsPending = !labelsOff && questions.any { it.labels == null }
        // Kayıt başladıysa iptal yarıda kesip aynı soruları ikinci kez ürettirmesin.
        withContext(NonCancellable) { queue.complete(photo.id, questions, labelsPending) }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun applyPlan(
        photo: QueuedPhoto,
        plan: EditPlan,
    ): List<EditedQuestion> =
        try {
            editor.applyPlan(photo, plan)
        } catch (e: Exception) {
            ensureActiveOrCleanUp()
            fallBack(photo, e)
        } catch (e: OutOfMemoryError) {
            fallBack(photo, e)
        }

    private fun fallBack(
        photo: QueuedPhoto,
        cause: Throwable,
    ): List<EditedQuestion> {
        logger.log(Level.WARNING, "Fotoğraf ${photo.id}: plan uygulanamadı, standart düzeltmeye geçildi", cause)
        return emptyList()
    }
}
