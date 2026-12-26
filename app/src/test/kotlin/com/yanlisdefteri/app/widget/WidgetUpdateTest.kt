package com.yanlisdefteri.app.widget

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
class WidgetUpdateTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = AppWidgetManager.getInstance(context)
    private val today = LocalDate.of(2026, 12, 25)
    private val pending = WidgetSummary(dueCount = 6, dailyGoal = 10, doneToday = 4, notebookEmpty = false)

    private fun addWidget(): Int = shadowOf(manager).createWidget(ReviewWidgetProvider::class.java, R.layout.widget_review)

    private fun description(id: Int): String =
        shadowOf(manager)
            .getViewFor(id)
            .findViewById<View>(R.id.widget_review_area)
            .contentDescription
            ?.toString()
            .orEmpty()

    private fun alarms() = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms

    @Test
    fun statesFollowTheNumbers() {
        assertEquals(WidgetState.Pending(6, 10, 4), widgetState(pending))
        assertEquals(WidgetState.NothingDue, widgetState(pending.copy(dueCount = 0)))
        assertEquals(WidgetState.GoalDone(10), widgetState(pending.copy(doneToday = 10)))
        assertEquals(WidgetState.GoalDone(12), widgetState(pending.copy(dueCount = 0, doneToday = 12)))
        assertEquals(WidgetState.EmptyNotebook, widgetState(pending.copy(notebookEmpty = true)))
    }

    @Test
    fun readFailuresBecomeUnavailableButCancellationPasses() =
        runTest {
            assertEquals(WidgetState.Unavailable, readState(null, today))
            assertEquals(WidgetState.Unavailable, readState({ throw IOException("okunamadı") }, today))
            assertEquals(WidgetState.Unavailable, readState({ awaitCancellation() }, today))
            try {
                readState({ throw CancellationException("iptal") }, today)
                fail("İptal yutulmamalı")
            } catch (expected: CancellationException) {
                assertEquals("iptal", expected.message)
            }
        }

    @Test
    fun dataChangeRedrawsTheWidgetForToday() =
        runTest {
            val id = addWidget()
            var asked: LocalDate? = null

            updateReviewWidgets(context, { day -> pending.also { asked = day } }, today)
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals(today, asked)
            assertEquals("6. Bugünkü tekrar. 10 sorudan 4’ü bitti", description(id))
        }

    @Test
    fun sourceIsNotReadWithoutWidgets() =
        runTest {
            var asked: LocalDate? = null

            updateReviewWidgets(context, { day -> pending.also { asked = day } }, today)

            assertNull(asked)
        }

    @Test
    @Config(sdk = [30])
    fun olderAndroidPicksTheSizeFromTheOptions() =
        runTest {
            val id = addWidget()
            manager.updateAppWidgetOptions(
                id,
                android.os.Bundle().apply { putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 130) },
            )

            updateReviewWidgets(context, { pending }, today)

            assertNull(shadowOf(manager).getViewFor(id).findViewById<TextView>(R.id.widget_title))
        }

    @Test
    fun refreshIsScheduledJustAfterTheNextLocalMidnight() {
        val zone = ZoneId.of("Europe/Istanbul")
        val now = ZonedDateTime.of(2026, 12, 31, 23, 59, 0, 0, zone)

        assertEquals(ZonedDateTime.of(2027, 1, 1, 0, 1, 0, 0, zone).toInstant().toEpochMilli(), nextDayRefreshMillis(now))
        val gap = ZonedDateTime.of(2026, 9, 5, 12, 0, 0, 0, ZoneId.of("America/Santiago"))
        assertEquals(
            LocalDate.of(2026, 9, 6),
            java.time.Instant
                .ofEpochMilli(nextDayRefreshMillis(gap))
                .atZone(gap.zone)
                .toLocalDate(),
        )
    }

    @Test
    fun timeChangeAndRefreshRescheduleOneInexactAlarm() {
        addWidget()
        val provider = ReviewWidgetProvider()

        for (action in listOf(Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED, ReviewWidgetProvider.ACTION_REFRESH)) {
            provider.onReceive(context, Intent(action))
        }

        val alarm = alarms().single()
        assertEquals(AlarmManager.RTC, alarm.type)
        provider.onReceive(context, Intent(AppWidgetManager.ACTION_APPWIDGET_DISABLED))
        assertEquals(0, alarms().size)
    }

    @Test
    fun noAlarmWithoutWidgets() {
        ReviewWidgetProvider().onReceive(context, Intent(Intent.ACTION_TIMEZONE_CHANGED))

        assertEquals(0, alarms().size)
    }

    @Test
    fun providerIsDeclaredForTheLauncher() {
        val info = context.packageManager.getReceiverInfo(ComponentName(context, ReviewWidgetProvider::class.java), 0)

        assertEquals(false, info.exported)
    }

    @Test
    fun requestUpdateDrawsTheFallbackUntilTheAppProvidesNumbers() {
        val id = addWidget()

        ReviewWidgetProvider.requestUpdate(context)

        val deadline = System.currentTimeMillis() + 5_000
        do {
            shadowOf(Looper.getMainLooper()).idle()
        } while (!description(id).endsWith("Görmek için dokun") && System.currentTimeMillis() < deadline)
        assertEquals("Yanlış defteri. Görmek için dokun", description(id))
    }
}
