package com.yanlisdefteri.app.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.yanlisdefteri.app.MainActivity

enum class WidgetDestination(
    val action: String,
) {
    REVIEW("com.yanlisdefteri.app.action.OPEN_REVIEW"),
    CAMERA("com.yanlisdefteri.app.action.OPEN_CAMERA"),
}

/** Widget'tan gelmeyen açılışlarda null döner. */
fun widgetDestination(intent: Intent?): WidgetDestination? = WidgetDestination.entries.find { it.action == intent?.action }

internal fun widgetPendingIntent(
    context: Context,
    destination: WidgetDestination,
): PendingIntent {
    val intent =
        Intent(context, MainActivity::class.java)
            .setAction(destination.action)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
    return PendingIntent.getActivity(
        context,
        destination.ordinal,
        intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
