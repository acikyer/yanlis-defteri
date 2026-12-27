package com.yanlisdefteri.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.util.Log
import com.yanlisdefteri.app.SystemZoneClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime

class ReviewWidgetProvider : AppWidgetProvider() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action !in refreshActions) {
            super.onReceive(context, intent)
            return
        }
        // Saat ve dilim yayınları widget yokken de gelir.
        if (!hasReviewWidgets(context)) return
        val application = context.applicationContext
        val owner = application as? WidgetSummaryOwner
        val clock = owner?.clock ?: SystemZoneClock()
        owner?.followWidgetChanges()
        scheduleNextDayRefresh(context, ZonedDateTime.now(clock))
        val source = widgetSource(owner)
        val request = nextWidgetRequest()
        val pending = goAsync()
        val handler = CoroutineExceptionHandler { _, error -> Log.e("ReviewWidget", "Widget güncellenemedi", error) }
        CoroutineScope(Dispatchers.Default + handler)
            .launch { updateReviewWidgets(application, source, LocalDate.now(clock), request) }
            .invokeOnCompletion { pending?.finish() }
    }

    // Kaynak kurulamazsa widget "okunamadı" gösterir, uygulama düşmez.
    @Suppress("TooGenericExceptionCaught")
    private fun widgetSource(owner: WidgetSummaryOwner?): WidgetSummarySource? =
        try {
            owner?.widgetSummarySource
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w("ReviewWidget", "Widget kaynağı kurulamadı", error)
            null
        }

    override fun onDisabled(context: Context) {
        cancelNextDayRefresh(context)
    }

    companion object {
        const val ACTION_REFRESH = "com.yanlisdefteri.app.action.REFRESH_WIDGET"

        private val refreshActions =
            setOf(
                AppWidgetManager.ACTION_APPWIDGET_UPDATE,
                AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                ACTION_REFRESH,
            )

        /** Kayıtlar değiştiğinde widget'ı yeniler. */
        fun requestUpdate(context: Context) {
            context.sendBroadcast(refreshIntent(context))
        }
    }
}
