package com.yanlisdefteri.app.processing.work

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val TAG = "ProcessingGate"

/** Arka plan işlerinin tuttuğu süreç genelindeki kilitler. */
class WorkerLocks {
    val processing = Mutex()
    val label = Mutex()
}

interface ProcessingGate {
    /** [block] koşarken hiçbir işlem ya da etiket işi çalışmaz ve kurulmaz. */
    suspend fun <T> whilePaused(block: suspend () -> T): T
}

class SchedulerProcessingGate(
    private val scheduler: ProcessingScheduler,
    private val locks: WorkerLocks,
) : ProcessingGate {
    override suspend fun <T> whilePaused(block: suspend () -> T): T {
        scheduler.raiseBarrier()
        try {
            scheduler.cancelAll()
            return locks.processing.withLock { locks.label.withLock { block() } }
        } finally {
            scheduler.lowerBarrier()
            withContext(NonCancellable) { resumeWaiting() }
        }
    }

    // Burada fırlatılan hata bloğun sonucunu ezer; bekleyen iş sonraki açılışta yine kurulur.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun resumeWaiting() {
        try {
            scheduler.resume()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Bekleyen işler yeniden başlatılamadı", e)
        }
    }
}
