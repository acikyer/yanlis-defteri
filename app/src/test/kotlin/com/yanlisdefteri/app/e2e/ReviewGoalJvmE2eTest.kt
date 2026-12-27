package com.yanlisdefteri.app.e2e

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import android.view.View
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.review.reminder.REMINDER_WORK
import com.yanlisdefteri.app.review.reminder.nextReminderAt
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.widget.ReviewWidgetProvider
import com.yanlisdefteri.app.widget.withPossessiveSuffix
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalTime
import java.time.ZonedDateTime

private const val TOGGLE = "Günlük bildirim"
private const val NEW_GOAL = 12

/** İzin, zamanlanan iş ve widget yalnız JVM'de okunabilir. */
@RunWith(AndroidJUnit4::class)
class ReviewGoalJvmE2eTest : ReviewGoalE2eBase() {
    private val notifications get() = shadowOf(application.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)

    @Before
    fun setUpWork() {
        WorkManagerTestInitHelper.initializeTestWorkManager(application)
        allowNotifications()
    }

    private fun allowNotifications() {
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notifications.setNotificationsEnabled(true)
    }

    private fun resumedActivity(): Activity {
        var found: Activity? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            found = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).single()
        }
        return checkNotNull(found)
    }

    private fun reminders(): List<WorkInfo> =
        WorkManager
            .getInstance(application)
            .getWorkInfosForUniqueWork(REMINDER_WORK)
            .get()
            .filterNot { it.state.isFinished }

    // Koşu sırasında geçmeyecek bir saat; beklenen an böylece sınırda gün değiştirmez.
    private fun hourAhead(hours: Int): Int = (ZonedDateTime.now(app.container.clock).hour + hours) % 24

    private fun setReminder(hour: Int) {
        runBlocking { app.data.settings.updatePreferences { it.copy(reminderMinutes = hour * 60) } }
    }

    private fun plannedAt(time: LocalTime): Long =
        nextReminderAt(ZonedDateTime.now(app.container.clock), time).toInstant().toEpochMilli()

    private fun waitReminder(time: LocalTime) =
        waitUntil {
            reminders().map { it.nextScheduleTimeMillis } ==
                listOf(plannedAt(time))
        }

    @Test
    @Covers("TEK-04")
    fun dailyNotificationTurnsOffAndAsksForTheMissingPermissionToTurnOn() {
        shadowOf(application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notifications.setNotificationsEnabled(false)
        openGoal()
        compose.onNodeWithText(TOGGLE).assertIsOn()

        scrollClick(TOGGLE)

        compose.onNodeWithText(TOGGLE).assertIsOff()
        compose.onNodeWithText("Saat").assertIsNotEnabled()
        assertNull(shadowOf(resumedActivity()).lastRequestedPermission)

        scrollClick(TOGGLE)

        val activity = resumedActivity()
        val asked = checkNotNull(shadowOf(activity).lastRequestedPermission)
        assertEquals(listOf(Manifest.permission.POST_NOTIFICATIONS), asked.requestedPermissions.toList())
        allowNotifications()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            activity.onRequestPermissionsResult(
                asked.requestCode,
                asked.requestedPermissions,
                intArrayOf(PackageManager.PERMISSION_GRANTED),
            )
        }
        compose.waitForIdle()
        compose.onNodeWithText(TOGGLE).assertIsOn()
        compose.onNodeWithText("Saat").assertIsEnabled()
    }

    @Test
    fun savingWithTheNotificationOffCancelsTheReminder() {
        val hour = hourAhead(6)
        setReminder(hour)
        openGoal()
        waitReminder(LocalTime.of(hour, 0))
        scrollClick(TOGGLE)

        click("Kaydet")

        waitText("Günde 10 soru, bildirim kapalı")
        assertEquals(false, preferences().reminderEnabled)
        waitUntil { reminders().isEmpty() }
    }

    /** Widget'ı ekrana koyar; dönen işlev ekran okuyucunun okuduğu yazıdır. */
    private fun addWidget(): () -> String {
        val manager = shadowOf(AppWidgetManager.getInstance(application))
        val id = manager.createWidget(ReviewWidgetProvider::class.java, R.layout.widget_review)
        ReviewWidgetProvider.requestUpdate(application)
        return {
            shadowOf(Looper.getMainLooper()).idle()
            manager
                .getViewFor(id)
                .findViewById<View>(R.id.widget_review_area)
                .contentDescription
                ?.toString()
                .orEmpty()
        }
    }

    private fun progress(goal: Int) = application.getString(R.string.widget_progress, goal, withPossessiveSuffix(0))

    @Test
    @Covers("TEK-06")
    fun savingShowsTheGoalOnHomeAndWidgetAndMovesTheReminder() {
        // Tekrar dün yapılmış olsun ki bugün soru beklesin.
        app.seedNotebook(reviewedOn = app.today.minusDays(1))
        val before = hourAhead(6)
        setReminder(before)
        val widget = addWidget()
        openGoal()
        waitUntil { progress(10) in widget() }
        waitReminder(LocalTime.of(before, 0))
        val hour = hourAhead(3)
        repeat(NEW_GOAL - 10) { tap("Artır") }
        pickHour(hour)
        scrollClick("Tamam")

        click("Kaydet")

        waitText("Günde $NEW_GOAL soru, bildirim ${time(hour)}")
        waitReminder(LocalTime.of(hour, 0))
        waitUntil { progress(NEW_GOAL) in widget() }
        tap("Geri")
        waitText(application.getString(R.string.home_review_not_started, NEW_GOAL))
    }

    @Test
    fun everyButtonDoesSomething() = probe(emptyMap(), ::openGoal)
}
