package com.yanlisdefteri.app.processing

import com.yanlisdefteri.data.db.PhotoEntity
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.logging.Level
import java.util.logging.Logger

/** Sıradaki fotoğrafları boşalana dek tek tek işler; çağıran süreç genelindeki kilidi tutar. */
class QueueRunner(
    private val steps: ProcessingSteps,
) {
    private val logger = Logger.getLogger(QueueRunner::class.java.name)
    private val queue = steps.queue

    suspend fun run() {
        queue.recoverInterrupted()
        val processor = PhotoProcessor(steps, VisionCircuit())
        while (true) {
            currentCoroutineContext().ensureActive()
            // Kayıt PROCESSING olduktan sonra gelen iptal, dönen fotoğrafı sahipsiz bırakmasın.
            val photo = withContext(NonCancellable) { queue.claimNext() } ?: return
            handle(processor, photo)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun handle(
        processor: PhotoProcessor,
        photo: PhotoEntity,
    ) {
        try {
            currentCoroutineContext().ensureActive()
            processor.process(photo)
        } catch (e: Exception) {
            ensureActiveOrCleanUp { queue.release(photo.id) }
            recordFailure(photo, e)
        } catch (e: OutOfMemoryError) {
            recordFailure(photo, e)
        }
    }

    private suspend fun recordFailure(
        photo: PhotoEntity,
        cause: Throwable,
    ) {
        logger.log(Level.WARNING, "Fotoğraf ${photo.id} işlenemedi (deneme ${photo.attempts})", cause)
        withContext(NonCancellable) { queue.fail(photo.id) }
    }
}
