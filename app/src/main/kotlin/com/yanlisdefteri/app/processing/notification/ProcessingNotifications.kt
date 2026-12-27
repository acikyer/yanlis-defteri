package com.yanlisdefteri.app.processing.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.R
import com.yanlisdefteri.data.db.BatchProgress

/** Tek bildirimde toplanan parti sonuçları. */
data class BatchSummary(
    val readyQuestions: Int,
    val savedWithoutLabels: Int,
    val retakePhotos: Int,
    val failedPhotos: Int,
)

private fun channel(
    context: Context,
    id: String,
    importance: Int,
    name: Int,
): NotificationChannelCompat =
    NotificationChannelCompat
        .Builder(id, importance)
        .setName(context.getString(name))
        .build()

class ProcessingNotifications(
    private val context: Context,
) {
    private val manager = NotificationManagerCompat.from(context)

    init {
        manager.createNotificationChannelsCompat(
            listOf(
                channel(context, PROGRESS_CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW, R.string.channel_processing),
                channel(context, RESULT_CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT, R.string.channel_results),
            ),
        )
    }

    fun progressNotification(progress: BatchProgress): Notification {
        val done = progress.finished
        val text = context.resources.getQuantityString(R.plurals.processing_progress, progress.total, done, progress.total)
        return NotificationCompat
            .Builder(context, PROGRESS_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.processing_title))
            .setContentText(text)
            .setProgress(progress.total, done, false)
            .setContentIntent(openApp(DESTINATION_QUEUE, QUEUE_REQUEST))
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    fun showProgress(progress: BatchProgress) = post(PROGRESS_ID, PROGRESS_CHANNEL, progressNotification(progress))

    fun clearProgress() = manager.cancel(PROGRESS_ID)

    fun showResult(result: BatchSummary) {
        val title = resultTitle(result) ?: return
        val text = resultText(result)
        val builder =
            NotificationCompat
                .Builder(context, RESULT_CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentIntent(openApp(DESTINATION_RESULTS, RESULTS_REQUEST))
                .setAutoCancel(true)
        if (text.isNotEmpty()) {
            builder.setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
        }
        post(RESULT_ID, RESULT_CHANNEL, builder.build())
    }

    private fun resultTitle(result: BatchSummary): String? =
        when {
            result.readyQuestions > 0 -> quantity(R.plurals.result_ready, result.readyQuestions)
            result.retakePhotos > 0 -> context.getString(R.string.result_retake_title)
            result.failedPhotos > 0 -> context.getString(R.string.result_failed_title)
            else -> null
        }

    private fun resultText(result: BatchSummary): String =
        listOfNotNull(
            result.retakePhotos.takeIf { it > 0 }?.let { quantity(R.plurals.result_retake, it) },
            result.savedWithoutLabels.takeIf { it > 0 }?.let { quantity(R.plurals.result_labels_later, it) },
            result.failedPhotos.takeIf { it > 0 }?.let { quantity(R.plurals.result_failed, it) },
        ).joinToString(" ")

    private fun quantity(
        id: Int,
        count: Int,
    ): String = context.resources.getQuantityString(id, count, count)

    // Ekler niyetleri ayırmaz; ayrı istek kodu olmazsa biri öbürünün hedefini ezer.
    private fun openApp(
        destination: String,
        requestCode: Int,
    ): PendingIntent {
        val intent =
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_DESTINATION, destination)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    // İzin canPost içinde denetlenir; lint bunu göremiyor.
    @SuppressLint("MissingPermission")
    private fun post(
        id: Int,
        channelId: String,
        notification: Notification,
    ) {
        if (canPost(channelId)) manager.notify(id, notification)
    }

    private fun canPost(channelId: String): Boolean {
        val permitted =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        return permitted &&
            manager.areNotificationsEnabled() &&
            manager.getNotificationChannelCompat(channelId)?.importance != NotificationManagerCompat.IMPORTANCE_NONE
    }

    companion object {
        const val EXTRA_DESTINATION = "destination"
        const val DESTINATION_RESULTS = "results"
        const val DESTINATION_QUEUE = "queue"
        private const val RESULTS_REQUEST = 0
        private const val QUEUE_REQUEST = 1
        const val PROGRESS_CHANNEL = "photo-processing"
        const val RESULT_CHANNEL = "results"
        const val PROGRESS_ID = 1
        const val RESULT_ID = 2
    }
}
