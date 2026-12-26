package com.yanlisdefteri.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

// Toplu kayıtta her satır için ayrı yenileme yapılmasın.
internal const val REFRESH_DELAY_MILLIS = 500L

internal fun hasReviewWidgets(context: Context): Boolean {
    val manager = AppWidgetManager.getInstance(context) ?: return false
    return manager.getAppWidgetIds(ComponentName(context, ReviewWidgetProvider::class.java)).isNotEmpty()
}

/** [changes] durulunca, ekranda widget varsa yenileme ister. */
internal suspend fun refreshWidgetsOnChange(
    context: Context,
    changes: Flow<*>,
) {
    changes.collectLatest {
        delay(REFRESH_DELAY_MILLIS)
        if (hasReviewWidgets(context)) ReviewWidgetProvider.requestUpdate(context)
    }
}
