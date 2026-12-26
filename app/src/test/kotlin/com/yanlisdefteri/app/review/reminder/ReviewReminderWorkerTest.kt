package com.yanlisdefteri.app.review.reminder

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.yanlisdefteri.app.review.FakeReviewGateway
import com.yanlisdefteri.app.review.FakeSettingsGateway
import com.yanlisdefteri.app.review.ReviewGateway
import com.yanlisdefteri.app.review.ReviewProgress
import com.yanlisdefteri.app.review.reviewCard
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
class ReviewReminderWorkerTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val notifications = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val settings = FakeSettingsGateway()
    private val gateway = FakeReviewGateway((1..20).map { reviewCard("$it") }, doneToday = 4)
    private var now = at("2040-05-10T10:00")

    private val dependencies =
        object : ReviewDependencies {
            override val reviewGateway = gateway
            override val reviewSettingsGateway = settings
        }

    private fun at(
        text: String,
        zone: String = "Europe/Istanbul",
    ): ZonedDateTime = LocalDateTime.parse(text).atZone(ZoneId.of(zone))

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun scheduler() = ReviewReminderScheduler(context, settings) { now }

    private fun work(): List<WorkInfo> = WorkManager.getInstance(context).getWorkInfosForUniqueWork(REMINDER_WORK).get()

    private fun pending() = work().single { !it.state.isFinished }

    private fun millis(text: String) = at(text).toInstant().toEpochMilli()

    private fun runWorker(
        attempt: Int = 0,
        from: ReviewDependencies = dependencies,
    ): ListenableWorker.Result {
        val factory =
            object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: WorkerParameters,
                ) = ReviewReminderWorker(appContext, workerParameters, from) { now }
            }
        val worker =
            TestListenableWorkerBuilder<ReviewReminderWorker>(context)
                .setWorkerFactory(factory)
                .setRunAttemptCount(attempt)
                .build()
        return runBlocking { worker.doWork() }
    }

    private fun posted(): Notification? = shadowOf(notifications).getNotification(REVIEW_NOTIFICATION_ID)

    private fun Notification.text(key: String) = extras.getCharSequence(key).toString()

    @Test
    fun postsNotificationAndSchedulesNextRun() {
        now = at("2040-05-10T18:00")
        assertEquals(ListenableWorker.Result.success(), runWorker())

        val notification = requireNotNull(posted())
        assertEquals("Bugün 6 soru tekrar bekliyor", notification.text(Notification.EXTRA_TITLE))
        assertEquals("Hedefin 10 soru, 4 tanesi bitti.", notification.text(Notification.EXTRA_TEXT))
        assertEquals("Günlük tekrar", notifications.getNotificationChannel(REVIEW_CHANNEL).name)
        val intent = shadowOf(notification.contentIntent).savedIntent
        assertTrue(intent.getBooleanExtra(EXTRA_OPEN_REVIEW, false))
        assertEquals("com.yanlisdefteri.app.MainActivity", intent.component?.className)
        assertEquals(Intent.ACTION_MAIN, intent.action)
        assertEquals(setOf(Intent.CATEGORY_LAUNCHER), intent.categories)
        assertEquals(millis("2040-05-11T18:00"), pending().nextScheduleTimeMillis)
    }

    @Test
    fun textWithoutProgressOmitsFinishedPart() {
        now = at("2040-05-10T18:00")
        gateway.doneToday = 0

        runWorker()

        assertEquals("Hedefin 10 soru.", requireNotNull(posted()).text(Notification.EXTRA_TEXT))
    }

    @Test
    fun reachedGoalPostsNothing() {
        now = at("2040-05-10T18:00")
        gateway.doneToday = 10

        assertEquals(ListenableWorker.Result.success(), runWorker())

        assertNull(posted())
    }

    @Test
    fun missingPermissionDoesNotCrash() {
        now = at("2040-05-10T18:00")
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        assertEquals(ListenableWorker.Result.success(), runWorker())

        assertNull(posted())
        assertEquals(millis("2040-05-11T18:00"), pending().nextScheduleTimeMillis)
    }

    @Test
    fun disabledReminderCancelsWork() {
        runBlocking { scheduler().sync() }
        settings.settings.value = settings.settings.value.copy(reminderEnabled = false)

        runWorker()

        assertNull(posted())
        assertTrue(work().all { it.state == WorkInfo.State.CANCELLED })
    }

    @Test
    fun readFailureRetriesThenGivesUpUntilTomorrow() {
        now = at("2040-05-10T18:00")
        val broken =
            object : ReviewDependencies {
                override val reviewGateway =
                    object : com.yanlisdefteri.app.review.ReviewGateway by gateway {
                        override fun progress(today: java.time.LocalDate): Flow<com.yanlisdefteri.app.review.ReviewProgress> =
                            flow { error("okunamadı") }
                    }
                override val reviewSettingsGateway = settings
            }

        assertEquals(ListenableWorker.Result.retry(), runWorker(attempt = 0, from = broken))
        assertEquals(ListenableWorker.Result.failure(), runWorker(attempt = 2, from = broken))

        assertEquals(millis("2040-05-11T18:00"), pending().nextScheduleTimeMillis)
    }

    @Test
    fun syncDoesNotPostponeOverdueWork() {
        runBlocking { scheduler().sync() }
        val first = pending()
        now = at("2040-05-10T18:05")

        runBlocking { scheduler().sync() }

        assertEquals(millis("2040-05-10T18:00"), pending().nextScheduleTimeMillis)
        assertEquals(first.id, pending().id)
    }

    @Test
    fun syncFollowsNewTimeZoneClockAndDisabling() {
        runBlocking { scheduler().sync() }
        settings.settings.value = settings.settings.value.copy(reminderTime = LocalTime.of(20, 0))
        runBlocking { scheduler().sync() }
        assertEquals(millis("2040-05-10T20:00"), pending().nextScheduleTimeMillis)

        now = at("2040-05-10T12:00", "Europe/Berlin")
        runBlocking { scheduler().sync() }
        assertEquals(at("2040-05-10T20:00", "Europe/Berlin").toInstant().toEpochMilli(), pending().nextScheduleTimeMillis)

        now = at("2040-05-01T12:00", "Europe/Berlin")
        runBlocking { scheduler().sync() }
        assertEquals(at("2040-05-01T20:00", "Europe/Berlin").toInstant().toEpochMilli(), pending().nextScheduleTimeMillis)

        settings.settings.value = settings.settings.value.copy(reminderEnabled = false)
        runBlocking { scheduler().sync() }
        assertTrue(work().all { it.state.isFinished })
    }

    @Test
    fun runBeforeTodaysTimeOnlyReschedules() {
        assertEquals(ListenableWorker.Result.success(), runWorker())

        assertNull(posted())
        assertEquals(millis("2040-05-10T18:00"), pending().nextScheduleTimeMillis)
    }

    private fun changingDuringRead(change: () -> Unit) =
        object : ReviewDependencies {
            override val reviewGateway =
                object : ReviewGateway by gateway {
                    override fun progress(today: LocalDate): Flow<ReviewProgress> =
                        flow {
                            change()
                            emit(ReviewProgress(3, 0))
                        }
                }
            override val reviewSettingsGateway = settings
        }

    @Test
    fun settingChangedDuringRunIsNotOverwritten() {
        now = at("2040-05-10T18:00")
        val later = settings.settings.value.copy(reminderTime = LocalTime.of(20, 0))
        val changed = changingDuringRead { settings.settings.value = later }

        runWorker(from = changed)

        assertEquals(millis("2040-05-10T20:00"), pending().nextScheduleTimeMillis)
    }

    @Test
    fun reminderTurnedOffDuringRunStaysOff() {
        now = at("2040-05-10T18:00")
        val changed = changingDuringRead { settings.settings.value = settings.settings.value.copy(reminderEnabled = false) }

        runWorker(from = changed)

        assertTrue(work().all { it.state.isFinished })
    }

    @Test
    fun givingUpAfterReminderWasTurnedOffSchedulesNothing() {
        now = at("2040-05-10T18:00")
        val changed =
            changingDuringRead {
                settings.settings.value = settings.settings.value.copy(reminderEnabled = false)
                error("okunamadı")
            }

        assertEquals(ListenableWorker.Result.failure(), runWorker(attempt = 2, from = changed))

        assertTrue(work().all { it.state.isFinished })
    }

    @Test
    fun runningWorkKeepsTheNextTimeItSetForItself() {
        val factory =
            object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: WorkerParameters,
                ) = ReviewReminderWorker(appContext, workerParameters, dependencies) { now }
            }
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration
                .Builder()
                .setExecutor(SynchronousExecutor())
                .setWorkerFactory(factory)
                .build(),
        )
        runBlocking { scheduler().sync() }
        val first = pending()
        now = at("2040-05-10T18:00")

        checkNotNull(WorkManagerTestInitHelper.getTestDriver(context)).setPeriodDelayMet(first.id)
        waitUntil { posted() != null && pending().state == WorkInfo.State.ENQUEUED && pending().generation > first.generation }

        assertEquals(first.id, pending().id)
        assertEquals(millis("2040-05-11T18:00"), pending().nextScheduleTimeMillis)
    }

    private fun waitUntil(done: () -> Boolean) {
        repeat(500) {
            if (done()) return
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        throw AssertionError("İş beklenen duruma gelmedi: ${work()}, bildirim ${posted()}")
    }
}
