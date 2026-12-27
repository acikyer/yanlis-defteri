package com.yanlisdefteri.app.testing.host;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Bundle;

// Bildirim yalnız paketin kendi sürecinden gönderilebilir; o süreçte Kotlin kütüphanesi bulunmaz.
public class NotificationHostActivity extends Activity {
    private static final String CHANNEL = "deneme";
    private static final long LIFETIME = 60_000;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String title = getIntent().getStringExtra("title");
        Intent settings =
                new Intent()
                        .setClassName("com.android.settings", "com.android.settings.Settings")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(
                new NotificationChannel(CHANNEL, CHANNEL, NotificationManager.IMPORTANCE_DEFAULT));
        Notification notification =
                new Notification.Builder(this, CHANNEL)
                        .setSmallIcon(android.R.drawable.ic_dialog_info)
                        .setContentTitle(title)
                        .setContentText("metin")
                        .setContentIntent(PendingIntent.getActivity(this, 0, settings, PendingIntent.FLAG_IMMUTABLE))
                        .setAutoCancel(true)
                        .setTimeoutAfter(LIFETIME)
                        .build();
        manager.notify(title.hashCode(), notification);
        finish();
    }
}
