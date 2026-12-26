package com.yanlisdefteri.app.processing

import kotlinx.coroutines.CancellationException
import java.util.logging.Level
import java.util.logging.Logger

enum class LabelRunResult { COMPLETED, RETRY_LATER, STOPPED }

private enum class Step { DONE, DEFERRED, OFFLINE, STOPPED }

/** Etiket bekleyen soruları sırayla etiketler. */
class LabelRunner(
    private val queue: LabelQueue,
    private val vision: VisionAssistant,
) {
    private val logger = Logger.getLogger(LabelRunner::class.java.name)

    suspend fun run(): LabelRunResult {
        var afterId = 0L
        var result = LabelRunResult.COMPLETED
        var finished = false
        while (!finished) {
            val question = queue.nextPending(afterId)
            when (question?.let { label(it) }) {
                null -> {
                    finished = true
                }

                Step.DONE -> {
                    Unit
                }

                Step.DEFERRED -> {
                    result = LabelRunResult.RETRY_LATER
                }

                Step.OFFLINE -> {
                    result = LabelRunResult.RETRY_LATER
                    finished = true
                }

                Step.STOPPED -> {
                    result = LabelRunResult.STOPPED
                    finished = true
                }
            }
            afterId = question?.id ?: afterId
        }
        return result
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun label(question: PendingQuestion): Step =
        try {
            when (val outcome = vision.label(question.imagePath, question.subjectHint)) {
                is VisionOutcome.Success -> {
                    queue.applyLabels(question.id, outcome.value)
                    Step.DONE
                }

                VisionOutcome.Unreadable -> {
                    queue.markUnlabelable(question.id)
                    Step.DONE
                }

                VisionOutcome.Offline, VisionOutcome.Temporary -> {
                    Step.OFFLINE
                }

                VisionOutcome.Rejected, VisionOutcome.NotConfigured -> {
                    Step.STOPPED
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.log(Level.WARNING, "Soru ${question.id} etiketlenemedi", e)
            Step.DEFERRED
        }
}
