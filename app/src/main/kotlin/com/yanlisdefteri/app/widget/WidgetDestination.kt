package com.yanlisdefteri.app.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.review.reminder.EXTRA_OPEN_REVIEW

enum class WidgetDestination(
    val action: String,
) {
    REVIEW("com.yanlisdefteri.app.action.OPEN_REVIEW"),
    CAMERA("com.yanlisdefteri.app.action.OPEN_CAMERA"),
}

/** Son uygulamalardan yeniden açılışta eski kamera isteği yinelenmez. */
fun Intent.asksForCamera(): Boolean =
    action == WidgetDestination.CAMERA.action && flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0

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
    // Kart modu bildirimle aynı ekten açılır.
    if (destination == WidgetDestination.REVIEW) intent.putExtra(EXTRA_OPEN_REVIEW, true)
    return PendingIntent.getActivity(
        context,
        destination.ordinal,
        intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
