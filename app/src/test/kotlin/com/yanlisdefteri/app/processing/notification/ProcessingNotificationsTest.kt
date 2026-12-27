package com.yanlisdefteri.app.processing.notification

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.data.db.BatchProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class ProcessingNotificationsTest {
    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val manager = application.getSystemService(NotificationManager::class.java)
    private val notifications by lazy { ProcessingNotifications(application) }

    @Before
    fun grantPermission() {
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun progress(
        done: Int,
        total: Int,
    ) = BatchProgress("parti", total, done, done, 0, 0, 0, finishedAt = null, notifiedAt = null)

    private fun result(): Notification? = shadowOf(manager).getNotification(ProcessingNotifications.RESULT_ID)

    private fun Notification.title() = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()

    private fun Notification.text() = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()

    @Test
    fun createsSilentProgressChannelAndDefaultResultChannel() {
        notifications.clearProgress()

        val progress = manager.getNotificationChannel(ProcessingNotifications.PROGRESS_CHANNEL)
        val results = manager.getNotificationChannel(ProcessingNotifications.RESULT_CHANNEL)
        assertEquals("Fotoğraf işleme", progress.name.toString())
        assertEquals(NotificationManager.IMPORTANCE_LOW, progress.importance)
        assertEquals("Sonuçlar", results.name.toString())
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, results.importance)
    }

    @Test
    fun progressNotificationIsOngoingWithProgressBar() {
        val notification = notifications.progressNotification(progress(3, 20))

        assertEquals("Fotoğraflar işleniyor", notification.title())
        assertEquals("3 / 20 bitti", notification.text())
        assertEquals(3, notification.extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals(20, notification.extras.getInt(Notification.EXTRA_PROGRESS_MAX))
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
    }

    @Test
    fun resultListsRetakesUnlabelledAndFailures() {
        notifications.showResult(BatchSummary(8, 1, 2, 1))

        assertEquals("8 soru hazır", result()?.title())
        assertEquals(
            "2 fotoğrafı yeniden çekmen gerekiyor. 1 soru doğrudan deftere eklendi; " +
                "ders ve konusu internet gelince dolar. 1 fotoğraf işlenemedi.",
            result()?.text(),
        )
    }

    @Test
    fun resultWithOnlyReadyQuestionsHasNoBody() {
        notifications.showResult(BatchSummary(1, 0, 0, 0))

        assertEquals("1 soru hazır", result()?.title())
        assertNull(result()?.text())
    }

    @Test
    fun titleFollowsWhatHappenedWhenNothingIsReady() {
        notifications.showResult(BatchSummary(0, 0, 1, 1))
        assertEquals("Fotoğrafları yeniden çekmen gerekiyor", result()?.title())

        notifications.showResult(BatchSummary(0, 0, 0, 2))
        assertEquals("Fotoğraflar işlenemedi", result()?.title())
        assertEquals("2 fotoğraf işlenemedi.", result()?.text())
    }

    @Test
    fun emptyBatchShowsNothing() {
        notifications.showResult(BatchSummary(0, 0, 0, 0))

        assertNull(result())
    }

    @Test
    fun tapOpensResultsWithImmutableIntent() {
        notifications.showResult(BatchSummary(1, 0, 0, 0))

        val pending = shadowOf(result()?.contentIntent as PendingIntent)
        assertEquals(MainActivity::class.java.name, pending.savedIntent.component?.className)
        assertEquals("results", pending.savedIntent.getStringExtra(ProcessingNotifications.EXTRA_DESTINATION))
        assertTrue(pending.flags and PendingIntent.FLAG_IMMUTABLE != 0)
    }

    @Test
    fun runningProgressOpensTheQueueWithoutOverwritingTheResultTarget() {
        notifications.showResult(BatchSummary(1, 0, 0, 0))
        val running = shadowOf(notifications.progressNotification(progress(0, 2)).contentIntent)

        assertEquals("queue", running.savedIntent.getStringExtra(ProcessingNotifications.EXTRA_DESTINATION))
        val finished = shadowOf(result()?.contentIntent as PendingIntent)
        assertEquals("results", finished.savedIntent.getStringExtra(ProcessingNotifications.EXTRA_DESTINATION))
    }

    @Test
    fun missingPermissionSkipsQuietly() {
        shadowOf(application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        notifications.showProgress(progress(0, 1))
        notifications.showResult(BatchSummary(1, 0, 0, 0))

        assertEquals(0, shadowOf(manager).size())
    }

    @Test
    fun disabledNotificationsSkipQuietly() {
        shadowOf(manager).setNotificationsEnabled(false)

        notifications.showResult(BatchSummary(1, 0, 0, 0))

        assertNull(result())
    }

    @Test
    fun closedChannelSkipsQuietly() {
        manager.createNotificationChannel(
            NotificationChannel(ProcessingNotifications.RESULT_CHANNEL, "Sonuçlar", NotificationManager.IMPORTANCE_NONE),
        )

        notifications.showResult(BatchSummary(1, 0, 0, 0))

        assertNull(result())
    }

    @Test
    fun manifestDeclaresPermissionsAndDataSyncService() {
        val packages = application.packageManager
        val requested =
            packages
                .getPackageInfo(application.packageName, PackageManager.GET_PERMISSIONS)
                .requestedPermissions
                .orEmpty()
                .toList()
        val service =
            packages.getServiceInfo(
                ComponentName(application, "androidx.work.impl.foreground.SystemForegroundService"),
                0,
            )

        val expected =
            listOf("POST_NOTIFICATIONS", "FOREGROUND_SERVICE", "FOREGROUND_SERVICE_DATA_SYNC", "INTERNET", "ACCESS_NETWORK_STATE")
                .map { "android.permission.$it" }
        assertTrue(requested.containsAll(expected))
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC, service.foregroundServiceType)
    }
}
