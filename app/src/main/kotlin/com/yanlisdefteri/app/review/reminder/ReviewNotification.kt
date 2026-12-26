package com.yanlisdefteri.app.review.reminder

import android.Manifest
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

/** MainActivity bu ek true gelince kart modunu açar. */
const val EXTRA_OPEN_REVIEW = "com.yanlisdefteri.app.extra.OPEN_REVIEW"

internal const val REVIEW_CHANNEL = "daily_review"
internal const val REVIEW_NOTIFICATION_ID = 4101

internal fun showReviewNotification(
    context: Context,
    count: Int,
    goal: Int,
    done: Int,
) {
    val manager = NotificationManagerCompat.from(context)
    if (count <= 0) {
        manager.cancel(REVIEW_NOTIFICATION_ID)
        return
    }
    val denied =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
    // İzin yoksa söylenecek yer ayar ekranıdır; burada yalnız gönderilmez.
    if (denied) return
    manager.createNotificationChannel(
        NotificationChannelCompat
            .Builder(REVIEW_CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
            .setName(context.getString(R.string.reminder_channel))
            .build(),
    )
    val open =
        Intent(context, MainActivity::class.java)
            // Başlatıcıyla aynı eylem ve kategori: uygulama simgesi ikinci bir ekran açmasın.
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .putExtra(EXTRA_OPEN_REVIEW, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    val text =
        if (done > 0) {
            context.getString(R.string.reminder_text_progress, goal, done)
        } else {
            context.getString(R.string.reminder_text, goal)
        }
    val notification =
        NotificationCompat
            .Builder(context, REVIEW_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_review)
            .setContentTitle(context.getString(R.string.reminder_title, count))
            .setContentText(text)
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    REVIEW_NOTIFICATION_ID,
                    open,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            ).setAutoCancel(true)
            .build()
    manager.notify(REVIEW_NOTIFICATION_ID, notification)
}
