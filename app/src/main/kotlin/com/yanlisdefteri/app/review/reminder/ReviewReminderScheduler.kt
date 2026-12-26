package com.yanlisdefteri.app.review.reminder

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import com.yanlisdefteri.app.review.ReviewSettings
import com.yanlisdefteri.app.review.ReviewSettingsGateway
import kotlinx.coroutines.flow.first
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

internal const val REMINDER_WORK = "review-reminder"
private const val PERIOD_HOURS = 24L
private const val TOLERANCE_MILLIS = 60_000L

class ReviewReminderScheduler(
    context: Context,
    private val settings: ReviewSettingsGateway,
    private val now: () -> ZonedDateTime = { ZonedDateTime.now() },
) {
    private val workManager by lazy { WorkManager.getInstance(context.applicationContext) }

    /** Uygulama açılışında ve ayar kaydında çağrılır; doğru kurulu işe dokunmaz. */
    suspend fun sync() {
        val current = settings.settings.first()
        if (!current.reminderEnabled) {
            cancel()
        } else if (!isScheduled(current)) {
            schedule(current)
        }
    }

    /** Ayarı kurmadan hemen önce okur; koşu sırasında değişen ayar ezilmez. */
    internal suspend fun reschedule() {
        val current = settings.settings.first()
        if (current.reminderEnabled) schedule(current) else cancel()
    }

    private suspend fun cancel() {
        workManager.cancelUniqueWork(REMINDER_WORK).await()
    }

    private suspend fun schedule(current: ReviewSettings) {
        val request =
            PeriodicWorkRequestBuilder<ReviewReminderWorker>(PERIOD_HOURS, TimeUnit.HOURS)
                .setNextScheduleTimeOverride(nextReminderAt(now(), current.reminderTime).toInstant().toEpochMilli())
                .addTag(tagFor(current))
                .build()
        workManager.enqueueUniquePeriodicWork(REMINDER_WORK, ExistingPeriodicWorkPolicy.UPDATE, request).await()
    }

    // Zamanı geçmiş ama henüz koşmamış iş ertesi güne ötelenmesin diye yalnız geç kalan kurulum yenilenir.
    private suspend fun isScheduled(current: ReviewSettings): Boolean {
        val latest = nextReminderAt(now(), current.reminderTime).toInstant().toEpochMilli() + TOLERANCE_MILLIS
        return workManager.getWorkInfosForUniqueWorkFlow(REMINDER_WORK).first().any { info ->
            !info.state.isFinished &&
                tagFor(current) in info.tags &&
                (info.state == WorkInfo.State.RUNNING || info.nextScheduleTimeMillis <= latest)
        }
    }

    private fun tagFor(current: ReviewSettings): String = "reminder:${current.reminderTime}@${now().zone.id}"
}
