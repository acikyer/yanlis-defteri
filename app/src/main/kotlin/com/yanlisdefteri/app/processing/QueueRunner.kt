package com.yanlisdefteri.app.processing

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.logging.Level
import java.util.logging.Logger

private const val MAX_ATTEMPTS = 3

/** Sıradaki fotoğrafları boşalana dek tek tek işler. */
class QueueRunner(
    private val queue: PhotoQueue,
    private val editor: PhotoEditor,
    private val vision: VisionAssistant,
) {
    private val logger = Logger.getLogger(QueueRunner::class.java.name)

    suspend fun run() {
        queue.recoverInterrupted()
        val processor = PhotoProcessor(queue, editor, vision, VisionCircuit())
        while (true) {
            currentCoroutineContext().ensureActive()
            val photo = queue.claimNext() ?: return
            handle(processor, photo)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun handle(
        processor: PhotoProcessor,
        photo: QueuedPhoto,
    ) {
        // Hakkı aşan fotoğraf süreci daha önce öldürmüştür; yeniden açılmaz.
        if (photo.attempt > MAX_ATTEMPTS) {
            withContext(NonCancellable) { queue.markFailed(photo.id) }
            return
        }
        try {
            processor.process(photo)
        } catch (e: CancellationException) {
            withContext(NonCancellable) { queue.release(photo.id) }
            throw e
        } catch (e: Exception) {
            recordFailure(photo, e)
        } catch (e: OutOfMemoryError) {
            recordFailure(photo, e)
        }
    }

    private suspend fun recordFailure(
        photo: QueuedPhoto,
        cause: Throwable,
    ) {
        logger.log(Level.WARNING, "Fotoğraf ${photo.id} işlenemedi (deneme ${photo.attempt})", cause)
        withContext(NonCancellable) {
            if (photo.attempt < MAX_ATTEMPTS) queue.retryLater(photo.id) else queue.markFailed(photo.id)
        }
    }
}
