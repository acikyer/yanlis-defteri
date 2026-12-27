package com.yanlisdefteri.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.util.Log
import android.util.SizeF
import android.widget.RemoteViews
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "ReviewWidget"
private const val READ_TIMEOUT_MILLIS = 8_000L

private val requests = AtomicLong()
private val drawLock = Any()
private var drawnRequest = 0L

/** İstek sırası; korutin geç başlasa da eski istek eski kalsın diye çağrı anında alınır. */
internal fun nextWidgetRequest(): Long = requests.incrementAndGet()

/** Kayıtlar değişince çağrılır; ekranda widget yoksa kaynak okunmaz. */
suspend fun updateReviewWidgets(
    context: Context,
    source: WidgetSummarySource?,
    today: LocalDate,
    request: Long = nextWidgetRequest(),
) {
    val manager = AppWidgetManager.getInstance(context) ?: return
    val ids = manager.getAppWidgetIds(ComponentName(context, ReviewWidgetProvider::class.java))
    if (ids.isEmpty()) return
    val state = readState(source, today)
    // Okuma kilit dışında: zaman aşımı kadar bekleyen bir okuma goAsync süresini başkasına yedirmesin.
    synchronized(drawLock) {
        if (request > drawnRequest) {
            ids.forEach { manager.updateAppWidget(it, sizedViews(context, state, manager, it)) }
            drawnRequest = request
        }
    }
}

// Kaynak hangi hatayı verirse versin widget boş kalmamalı.
@Suppress("TooGenericExceptionCaught")
internal suspend fun readState(
    source: WidgetSummarySource?,
    today: LocalDate,
): WidgetState {
    if (source == null) return WidgetState.Unavailable
    return try {
        val summary = withTimeoutOrNull(READ_TIMEOUT_MILLIS) { source.summary(today) }
        summary?.let(::widgetState) ?: WidgetState.Unavailable
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.e(TAG, "Widget sayıları okunamadı", error)
        WidgetState.Unavailable
    }
}

private fun sizedViews(
    context: Context,
    state: WidgetState,
    manager: AppWidgetManager,
    id: Int,
): RemoteViews {
    val wideMinWidth = wideMinWidthDp(context)
    val tallMinHeight = tallMinHeightDp(context)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        return RemoteViews(
            mapOf(
                SizeF(1f, 1f) to widgetViews(context, state, WidgetSize.COMPACT),
                SizeF(wideMinWidth.toFloat(), 1f) to widgetViews(context, state, WidgetSize.LOW),
                SizeF(wideMinWidth.toFloat(), tallMinHeight.toFloat()) to widgetViews(context, state, WidgetSize.TALL),
            ),
        )
    }
    // En küçük ölçüler alınır: yön ne olursa olsun yazı taşmasın.
    val options = manager.getAppWidgetOptions(id)
    val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
    val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
    val size =
        when {
            width in 1 until wideMinWidth -> WidgetSize.COMPACT
            height >= tallMinHeight -> WidgetSize.TALL
            else -> WidgetSize.LOW
        }
    return widgetViews(context, state, size)
}
