package com.yanlisdefteri.app.ui.gallery

import android.net.Uri
import com.yanlisdefteri.app.gallery.SharpnessCheck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private const val PARALLEL_MEASUREMENTS = 2

/** Seçili fotoğrafları arka planda sırayla ölçer; seçimden çıkanın ölçümü iptal edilir. */
internal class BlurMeasurements(
    private val scope: CoroutineScope,
    private val sharpness: SharpnessCheck,
    private val onMeasured: (Long, Boolean) -> Unit,
) {
    private val jobs = HashMap<Long, Job>()
    private val permits = Semaphore(PARALLEL_MEASUREMENTS)

    fun sync(
        selection: List<Long>,
        measured: Set<Long>,
        uriOf: (Long) -> Uri?,
    ) {
        // toSet sırayı korur; ölçüm seçim sırasıyla ilerler.
        val selected = selection.toSet()
        val dropped = jobs.keys.filter { it !in selected }
        dropped.forEach { jobs.remove(it)?.cancel() }
        selected
            .filter { it !in jobs && it !in measured }
            .forEach { key -> uriOf(key)?.let { jobs[key] = measure(key, it) } }
    }

    private fun measure(
        key: Long,
        uri: Uri,
    ): Job =
        scope.launch {
            val blurry = permits.withPermit { sharpness.isBlurry(uri) }
            // Açılamayan görsel bulanık sayılmaz; okunamadığı ekleme sırasında söylenir.
            onMeasured(key, blurry == true)
        }
}
