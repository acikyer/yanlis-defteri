package com.yanlisdefteri.app.processing

import com.yanlisdefteri.core.ai.PhotoAnalysis
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.question.QuestionRepository
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import java.util.logging.Level
import java.util.logging.Logger

enum class LabelRunResult { COMPLETED, RETRY_LATER, STOPPED }

private const val MAX_FAILURES_IN_A_ROW = 2

private enum class Step { NEXT, OFFLINE, BUSY, REFUSED, UNREADABLE, STOPPED }

/** Son atlanan soru; sonraki koşu ondan sonrasından başlar ki bozuk sorular sırayı tıkamasın. */
interface LabelCursor {
    var lastSkippedId: String?
}

private class Streak {
    var temporary = 0
    var refused = 0
    var unreadable = 0
    var postponed = false
    private var labelled = false
    private val unanswered = mutableListOf<QuestionEntity>()

    fun success() {
        temporary = 0
        refused = 0
        unreadable = 0
        labelled = true
    }

    fun temporaryFailure(): Step {
        refused = 0
        unreadable = 0
        postponed = true
        return if (++temporary >= MAX_FAILURES_IN_A_ROW) Step.BUSY else Step.NEXT
    }

    fun refusal(): Step {
        temporary = 0
        unreadable = 0
        return if (++refused >= MAX_FAILURES_IN_A_ROW) Step.REFUSED else Step.NEXT
    }

    fun unreadableAnswer(question: QuestionEntity): Step {
        temporary = 0
        refused = 0
        unanswered += question
        if (++unreadable < MAX_FAILURES_IN_A_ROW) return Step.NEXT
        // Art arda gelen yanıtsızlık sorudan değil ayardan olabilir; bunlar bekler.
        repeat(unreadable) { unanswered.removeAt(unanswered.lastIndex) }
        return Step.UNREADABLE
    }

    /** Başka soru etiketlenebildiyse ayar çalışıyordur; yanıtsız kalan sorunun kendisidir. */
    fun failed(): List<QuestionEntity> = if (labelled) unanswered else emptyList()

    fun result(stop: Step?): LabelRunResult =
        when {
            stop == Step.STOPPED -> LabelRunResult.STOPPED
            stop == Step.OFFLINE || postponed -> LabelRunResult.RETRY_LATER
            stop == Step.REFUSED || stop == Step.UNREADABLE -> LabelRunResult.STOPPED
            else -> LabelRunResult.COMPLETED
        }
}

/** Etiket bekleyen soruları sırayla etiketler; [image] dosya yoksa null döner. */
class LabelRunner(
    private val questions: QuestionRepository,
    private val vision: VisionAssistant,
    private val cursor: LabelCursor,
    private val problems: LabelProblemStore,
    private val image: suspend (QuestionEntity) -> ByteArray?,
) {
    private val logger = Logger.getLogger(LabelRunner::class.java.name)

    suspend fun run(): LabelRunResult {
        val tried = mutableSetOf<String>()
        val streak = Streak()
        var stop: Step? = null
        var waiting = untried(tried)
        while (stop == null && waiting.isNotEmpty()) {
            stop =
                waiting
                    .asFlow()
                    .map {
                        tried += it
                        label(it, streak)
                    }.firstOrNull { it != Step.NEXT }
            waiting = untried(tried)
        }
        streak.failed().forEach { asked ->
            // Koşu sırasında görseli ya da etiketi değişen soruya dokunulmaz.
            pending(asked.id)?.takeIf { it.imageFile == asked.imageFile }?.let { giveUp(it) }
        }
        problems.forgetUnlessWaiting(questions)
        return streak.result(stop)
    }

    private suspend fun untried(tried: Set<String>): List<String> {
        val ids = questions.observePendingTags().first().map { it.id }
        val start = ids.indexOf(cursor.lastSkippedId) + 1
        return (ids.drop(start) + ids.take(start)).filterNot { it in tried }
    }

    // Liste eskiyebilir; analizden önce kayıt yeniden okunur.
    private suspend fun pending(id: String) = questions.get(id)?.takeIf { it.tagState == TagState.PENDING }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun label(
        id: String,
        streak: Streak,
    ): Step =
        try {
            pending(id)?.let { read(it, streak) } ?: Step.NEXT
        } catch (e: Exception) {
            ensureActiveOrCleanUp()
            skip(id, e)
        } catch (e: OutOfMemoryError) {
            skip(id, e)
        }

    private suspend fun read(
        listed: QuestionEntity,
        streak: Streak,
    ): Step {
        var question: QuestionEntity? = listed
        var jpeg: ByteArray? = null
        var lost = false
        while (question != null && jpeg == null && !lost) {
            jpeg = image(question)
            if (jpeg == null) {
                val fresh = pending(question.id)
                // Dosya yoksa ve kayıt hâlâ onu gösteriyorsa görsel kayıptır.
                lost = fresh?.imageFile == question.imageFile
                question = fresh
            }
        }
        return when {
            question == null -> Step.NEXT
            jpeg == null -> giveUp(question)
            else -> apply(question, ask(jpeg), streak)
        }
    }

    private suspend fun ask(jpeg: ByteArray): VisionOutcome<PhotoAnalysis> {
        val generation = problems.generation
        val first = vision.analyze(jpeg)
        val outcome = if (first == VisionOutcome.Unreadable) vision.analyze(jpeg) else first
        // Soru içermeyen yanıt da etiket getirmez; ekran bunu başarı saymamalı.
        val empty = outcome is VisionOutcome.Success && outcome.value.questions.isEmpty()
        problems.record(if (empty) VisionOutcome.Unreadable else outcome, generation)
        return outcome
    }

    private suspend fun apply(
        question: QuestionEntity,
        outcome: VisionOutcome<PhotoAnalysis>,
        streak: Streak,
    ): Step =
        when (outcome) {
            is VisionOutcome.Success -> {
                val found = outcome.value.questions.let { all -> all.firstOrNull { it.main } ?: all.firstOrNull() }
                if (found == null) {
                    postpone(question, streak)
                } else {
                    streak.success()
                    questions.applyAiTags(question.id, found.toTags(question.recipe.unsureFrame))
                    Step.NEXT
                }
            }

            VisionOutcome.Unreadable -> {
                postpone(question, streak)
            }

            VisionOutcome.Offline -> {
                Step.OFFLINE
            }

            VisionOutcome.Temporary -> {
                cursor.lastSkippedId = question.id
                streak.temporaryFailure()
            }

            VisionOutcome.Refused -> {
                cursor.lastSkippedId = question.id
                streak.refusal()
            }

            VisionOutcome.Rejected, VisionOutcome.NotConfigured -> {
                Step.STOPPED
            }
        }

    private fun postpone(
        question: QuestionEntity,
        streak: Streak,
    ): Step {
        cursor.lastSkippedId = question.id
        return streak.unreadableAnswer(question)
    }

    private suspend fun giveUp(question: QuestionEntity): Step {
        questions.setTagState(question.id, TagState.FAILED)
        return Step.NEXT
    }

    // Hatalı soru PENDING kalır ve sonraki kurulumda denenir; sonsuz yeniden deneme üretmez.
    private fun skip(
        id: String,
        cause: Throwable,
    ): Step {
        logger.log(Level.WARNING, "Soru $id etiketlenemedi", cause)
        return Step.NEXT
    }
}
