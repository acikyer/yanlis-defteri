package com.yanlisdefteri.app.processing

import com.yanlisdefteri.core.ai.PhotoAnalysis
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.question.TagQueue
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import java.util.logging.Level
import java.util.logging.Logger

enum class LabelRunResult { COMPLETED, RETRY_LATER, STOPPED }

private enum class Step { NEXT, OFFLINE, STOPPED }

/** Etiket bekleyen soruları sırayla etiketler; [image] dosya yoksa null döner. */
class LabelRunner(
    private val queue: TagQueue,
    private val vision: VisionAssistant,
    private val image: suspend (QuestionEntity) -> ByteArray?,
) {
    private val logger = Logger.getLogger(LabelRunner::class.java.name)

    suspend fun run(): LabelRunResult {
        val tried = mutableSetOf<String>()
        var stop: Step? = null
        var waiting = untried(tried)
        while (stop == null && waiting.isNotEmpty()) {
            stop =
                waiting
                    .asFlow()
                    .map {
                        tried += it.id
                        label(it)
                    }.firstOrNull { it != Step.NEXT }
            waiting = untried(tried)
        }
        return when (stop) {
            Step.OFFLINE -> LabelRunResult.RETRY_LATER
            Step.STOPPED -> LabelRunResult.STOPPED
            else -> LabelRunResult.COMPLETED
        }
    }

    private suspend fun untried(tried: Set<String>) = queue.observePendingTags().first().filterNot { it.id in tried }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun label(question: QuestionEntity): Step =
        try {
            val jpeg = image(question)
            if (jpeg == null) giveUp(question) else apply(question, ask(jpeg))
        } catch (e: Exception) {
            ensureActiveOrCleanUp()
            skip(question, e)
        } catch (e: OutOfMemoryError) {
            skip(question, e)
        }

    private suspend fun ask(jpeg: ByteArray): VisionOutcome<PhotoAnalysis> {
        val outcome = vision.analyze(jpeg)
        return if (outcome == VisionOutcome.Unreadable) vision.analyze(jpeg) else outcome
    }

    private suspend fun apply(
        question: QuestionEntity,
        outcome: VisionOutcome<PhotoAnalysis>,
    ): Step =
        when (outcome) {
            is VisionOutcome.Success -> {
                val found = outcome.value.questions.let { all -> all.firstOrNull { it.main } ?: all.firstOrNull() }
                if (found == null) {
                    giveUp(question)
                } else {
                    queue.applyAiTags(question.id, found.toTags())
                    Step.NEXT
                }
            }

            VisionOutcome.Unreadable -> {
                giveUp(question)
            }

            VisionOutcome.Offline, VisionOutcome.Temporary -> {
                Step.OFFLINE
            }

            VisionOutcome.Rejected, VisionOutcome.NotConfigured -> {
                Step.STOPPED
            }
        }

    private suspend fun giveUp(question: QuestionEntity): Step {
        queue.setTagState(question.id, TagState.FAILED)
        return Step.NEXT
    }

    // Hatalı soru PENDING kalır ve sonraki kurulumda denenir; sonsuz yeniden deneme üretmez.
    private fun skip(
        question: QuestionEntity,
        cause: Throwable,
    ): Step {
        logger.log(Level.WARNING, "Soru ${question.id} etiketlenemedi", cause)
        return Step.NEXT
    }
}
