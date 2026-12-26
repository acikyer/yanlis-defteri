package com.yanlisdefteri.app.processing

import com.yanlisdefteri.core.ai.EditCommands
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.ProcessingStep
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.question.QuestionImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.util.logging.Level
import java.util.logging.Logger

/** Bir fotoğraf için yazılmış soru dosyaları; kayıt sahiplenmezse silinir. */
internal class WrittenImages(
    private val files: FileStore,
) {
    private val images = mutableListOf<QuestionImage>()

    suspend fun save(rendered: RenderedQuestion): QuestionImage =
        withContext(NonCancellable) { rendered.save().also { images += it } }

    suspend fun discard(image: QuestionImage) {
        delete(listOf(image))
        images -= image
    }

    suspend fun discardAll() = delete(images)

    private suspend fun delete(doomed: List<QuestionImage>) =
        withContext(NonCancellable + Dispatchers.IO) {
            files.delete(doomed.flatMap { listOf(it.imageFile, it.thumbFile) })
        }
}

/** Reçeteyi soru görseline çevirir ve gerekirse bir kontrol turu uygular. */
internal class QuestionRenderer(
    private val steps: ProcessingSteps,
    private val circuit: VisionCircuit,
) {
    private val logger = Logger.getLogger(QuestionRenderer::class.java.name)
    private val queue = steps.queue

    /** Bellekte aynı anda tek sonuç görüntüsü tutulur. */
    suspend fun produce(
        photo: PhotoEntity,
        session: PhotoSession,
        recipe: EditRecipe,
        checked: Boolean,
        written: WrittenImages,
    ): QuestionImage {
        queue.updateStep(photo.id, ProcessingStep.STRAIGHTENING)
        var refined: EditRecipe? = null
        val first =
            session.render(recipe).use { rendered ->
                if (checked && !circuit.isOpen) refined = correction(photo, rendered, recipe)
                written.save(rendered)
            }
        val second = refined?.let { rerender(photo, session, it, written) } ?: return first
        written.discard(first)
        return second
    }

    /** Kontrol turu yeni reçete isterse onu döner; hata ilk sonucu korur. */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun correction(
        photo: PhotoEntity,
        rendered: RenderedQuestion,
        recipe: EditRecipe,
    ): EditRecipe? {
        queue.updateStep(photo.id, ProcessingStep.CHECKING)
        return try {
            val outcome = steps.vision.check(rendered.checkJpeg())
            circuit.record(outcome)
            val check = (outcome as? VisionOutcome.Success)?.value
            check
                ?.takeUnless { it.ok }
                ?.commands
                ?.keepingUserTurns(photo)
                ?.refine(recipe)
                ?.takeIf { it != recipe }
        } catch (e: Exception) {
            ensureActiveOrCleanUp()
            keepFirst(photo, e)
        } catch (e: OutOfMemoryError) {
            keepFirst(photo, e)
        }
    }

    private fun EditCommands.keepingUserTurns(photo: PhotoEntity): EditCommands {
        val turns = quarterTurns ?: 0
        // İnce açı reddedilen dönüşün kalanıdır; tek başına uygulanırsa düz görseli eğer.
        return if (photo.regionTurns == null || turns == 0) this else copy(quarterTurns = null, fineRotation = 0.0)
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun rerender(
        photo: PhotoEntity,
        session: PhotoSession,
        recipe: EditRecipe,
        written: WrittenImages,
    ): QuestionImage? =
        try {
            session.render(recipe).use { written.save(it) }
        } catch (e: Exception) {
            ensureActiveOrCleanUp()
            keepFirst(photo, e)
        } catch (e: OutOfMemoryError) {
            keepFirst(photo, e)
        }

    private fun keepFirst(
        photo: PhotoEntity,
        cause: Throwable,
    ): Nothing? {
        logger.log(Level.WARNING, "Fotoğraf ${photo.id}: kontrol düzeltmesi yapılamadı, ilk sonuç kaldı", cause)
        return null
    }
}
