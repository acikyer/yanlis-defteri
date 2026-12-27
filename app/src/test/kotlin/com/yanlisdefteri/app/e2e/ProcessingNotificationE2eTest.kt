package com.yanlisdefteri.app.e2e

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.data.db.BatchProgress
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** Süren işlem bildirimindeki gerçek PendingIntent gerçek etkinliği açar. */
@RunWith(AndroidJUnit4::class)
class ProcessingNotificationE2eTest : AppE2eTest() {
    private val application = ApplicationProvider.getApplicationContext<Application>()

    private fun tappedProgressNotification(): Intent {
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        ProcessingNotifications(application).showProgress(BatchProgress("parti", 3, 1, 1, 0, 0, 0, null, null))
        val manager = application.getSystemService(NotificationManager::class.java)
        val posted = shadowOf(manager).getNotification(ProcessingNotifications.PROGRESS_ID)
        posted.contentIntent.send()
        return checkNotNull(shadowOf(application).nextStartedActivity)
    }

    private fun assertQueueShown() {
        waitDescription("Geri")
        waitText("Sıraya fotoğraf ekle")
        absent("A4 hazırla")
    }

    @Test
    @Covers("BIL-03")
    fun tappingWhileTheAppIsClosedOpensTheQueue() {
        launch(tappedProgressNotification())

        assertQueueShown()
    }

    @Test
    @Covers("BIL-03")
    fun tappingWhileTheAppIsOpenOpensTheQueueAndBackReturnsHome() {
        launchHome()
        val tapped = tappedProgressNotification()

        onActivity {
            val launched = it.intent
            InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, tapped)
            // ActivityScenario etkinliği açılış niyetinden tanır; değişik kalırsa kapanışı göremez.
            it.intent = launched
        }

        assertQueueShown()
        systemBack()
        shown("A4 hazırla")
        assertEquals(false, hasLeftApp())
    }
}
