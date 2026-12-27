package com.yanlisdefteri.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch

// Toplu kayıtta her satır için ayrı yenileme yapılmasın.
internal const val REFRESH_DELAY_MILLIS = 500L

internal const val RETRY_MIN_MILLIS = 1_000L
internal const val RETRY_MAX_MILLIS = 60_000L
private const val MAX_DOUBLINGS = 6L
private const val TAG = "ReviewWidget"

internal fun hasReviewWidgets(context: Context): Boolean {
    val manager = AppWidgetManager.getInstance(context) ?: return false
    return manager.getAppWidgetIds(ComponentName(context, ReviewWidgetProvider::class.java)).isNotEmpty()
}

/** Geçici bir okuma hatası izlemeyi bitirmesin; artan aralıkla yeniden bağlanır. */
internal fun <T> Flow<T>.retryWithBackoff(): Flow<T> =
    retryWhen { cause, attempt ->
        if (cause is CancellationException) throw cause
        if (cause !is Exception) return@retryWhen false
        Log.e(TAG, "Widget değişiklikleri izlenemedi", cause)
        delay(minOf(RETRY_MIN_MILLIS shl minOf(attempt, MAX_DOUBLINGS).toInt(), RETRY_MAX_MILLIS))
        true
    }

/** [changes] durulunca, ekranda widget varsa yenileme ister; tek bir yenileme hatası izlemeyi bitirmez. */
@Suppress("TooGenericExceptionCaught")
internal suspend fun refreshWidgetsOnChange(
    context: Context,
    changes: Flow<*>,
) {
    changes.collectLatest {
        delay(REFRESH_DELAY_MILLIS)
        try {
            if (hasReviewWidgets(context)) ReviewWidgetProvider.requestUpdate(context)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Widget yenilenemedi", error)
        }
    }
}

/** Widget değişimlerini izleyen tek iş; iş bittiyse sonraki [follow] yeniden başlatır. */
internal class WidgetFollower(
    private val context: Context,
    private val scope: CoroutineScope,
    private val changes: () -> Flow<*>,
) {
    private var job: Job? = null

    // Widget işi uygulamayı düşürmemeli; hata kaydedilir.
    @Suppress("TooGenericExceptionCaught")
    fun follow() {
        // Widget yokken veritabanı yalnız izlemek için açılmaz; iş başlamadığından sonraki çağrı kaybolmaz.
        if (job?.isActive == true || !widgetsPresent()) return
        job =
            scope.launch {
                try {
                    // Kaynağın kurulması da akışın içinde olmalı ki hatası yeniden denensin.
                    refreshWidgetsOnChange(context, flow { emitAll(changes()) }.retryWithBackoff())
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Log.w(TAG, "Widget izleme durdu", error)
                }
            }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun widgetsPresent(): Boolean =
        try {
            hasReviewWidgets(context)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Widget izleme durdu", error)
            false
        }
}
