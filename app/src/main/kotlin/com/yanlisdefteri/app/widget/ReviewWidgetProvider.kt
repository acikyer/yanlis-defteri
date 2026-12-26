package com.yanlisdefteri.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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
        if (!hasWidgets(context)) return
        scheduleNextDayRefresh(context)
        val application = context.applicationContext
        val source = (application as? WidgetSummaryOwner)?.widgetSummarySource
        val pending = goAsync()
        val handler = CoroutineExceptionHandler { _, error -> Log.e("ReviewWidget", "Widget güncellenemedi", error) }
        CoroutineScope(Dispatchers.Default + handler)
            .launch { updateReviewWidgets(application, source) }
            .invokeOnCompletion { pending?.finish() }
    }

    override fun onDisabled(context: Context) {
        cancelNextDayRefresh(context)
    }

    private fun hasWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        return manager.getAppWidgetIds(ComponentName(context, ReviewWidgetProvider::class.java)).isNotEmpty()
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
