package com.yanlisdefteri.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.ZonedDateTime

// Gün hesabını kaynakla aynı ana denk getirmemek için küçük bir pay.
private const val AFTER_MIDNIGHT_MINUTES = 1L

internal fun nextDayRefreshMillis(now: ZonedDateTime): Long =
    now
        .toLocalDate()
        .plusDays(1)
        .atStartOfDay(now.zone)
        .plusMinutes(AFTER_MIDNIGHT_MINUTES)
        .toInstant()
        .toEpochMilli()

// Uyandırmayan, kesin olmayan alarm: izin istemez, telefon uyanınca çalışır.
internal fun scheduleNextDayRefresh(
    context: Context,
    now: ZonedDateTime = ZonedDateTime.now(),
) {
    val alarms = context.getSystemService(AlarmManager::class.java) ?: return
    alarms.set(AlarmManager.RTC, nextDayRefreshMillis(now), refreshPendingIntent(context))
}

internal fun cancelNextDayRefresh(context: Context) {
    context.getSystemService(AlarmManager::class.java)?.cancel(refreshPendingIntent(context))
}

internal fun refreshIntent(context: Context): Intent =
    Intent(context, ReviewWidgetProvider::class.java).setAction(ReviewWidgetProvider.ACTION_REFRESH)

private fun refreshPendingIntent(context: Context): PendingIntent =
    PendingIntent.getBroadcast(
        context,
        0,
        refreshIntent(context),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
