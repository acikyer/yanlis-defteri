package com.yanlisdefteri.app.review.reminder

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.yanlisdefteri.app.review.attempt
import kotlinx.coroutines.flow.first
import java.time.ZonedDateTime

private const val TAG = "ReviewReminder"
private const val MAX_ATTEMPTS = 3

class ReviewReminderWorker(
    context: Context,
    params: WorkerParameters,
    private val dependencies: ReviewDependencies,
    private val now: () -> ZonedDateTime,
) : CoroutineWorker(context, params) {
    /** WorkManager'ın varsayılan fabrikası bu imzayı arar. */
    constructor(context: Context, params: WorkerParameters) : this(
        context,
        params,
        requireNotNull(context.applicationContext as? ReviewDependencies) { "Application ReviewDependencies uygulamıyor" },
        { ZonedDateTime.now() },
    )

    override suspend fun doWork(): Result {
        val scheduler = ReviewReminderScheduler(applicationContext, dependencies.reviewSettingsGateway, now)
        return when {
            attempt("Tekrar bildirimi") { remind(scheduler) } != null -> Result.success()
            runAttemptCount + 1 < MAX_ATTEMPTS -> Result.retry()
            else -> giveUp(scheduler)
        }
    }

    private suspend fun giveUp(scheduler: ReviewReminderScheduler): Result {
        Log.e(TAG, "Bugünkü bildirim atlandı; yarına yeniden kuruluyor")
        attempt("Tekrar bildirimini yeniden kurma") {
            scheduler.schedule(dependencies.reviewSettingsGateway.settings.first())
        }
        return Result.failure()
    }

    private suspend fun remind(scheduler: ReviewReminderScheduler) {
        val settings = dependencies.reviewSettingsGateway.settings.first()
        if (!settings.reminderEnabled) {
            scheduler.cancel()
            return
        }
        val progress = dependencies.reviewGateway.progress(now().toLocalDate()).first()
        showReviewNotification(
            applicationContext,
            reminderCount(progress, settings.dailyGoal),
            settings.dailyGoal,
            progress.doneToday,
        )
        // Her koşuda yeniden hesaplanır; saat dilimi ya da yaz saati değişince kaymaz.
        scheduler.schedule(settings)
    }
}
