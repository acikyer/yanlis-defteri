package com.yanlisdefteri.app.widget

import android.app.AlarmManager
import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.YanlisDefteriApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

// Gerçek uygulamanın widget izlemesi elle çizilen sayıların üstüne yazmasın.
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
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

    private suspend fun olderAndroidViews(
        width: Int,
        height: Int,
    ): View {
        val id = addWidget()
        val options =
            Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, width)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, height)
            }
        manager.updateAppWidgetOptions(id, options)
        updateReviewWidgets(context, { pending }, today)
        shadowOf(Looper.getMainLooper()).idle()
        return shadowOf(manager).getViewFor(id)
    }

    @Test
    @Config(sdk = [30])
    fun olderAndroidDropsTextsWhenNarrow() =
        runTest {
            assertNull(olderAndroidViews(130, 100).findViewById<TextView>(R.id.widget_title))
        }

    @Test
    @Config(sdk = [30])
    fun olderAndroidUsesOneLineWhenLow() =
        runTest {
            assertEquals(1, olderAndroidViews(300, 64).findViewById<TextView>(R.id.widget_message).maxLines)
        }

    @Test
    @Config(sdk = [30])
    fun olderAndroidUsesTwoLinesWhenTall() =
        runTest {
            assertEquals(2, olderAndroidViews(300, 100).findViewById<TextView>(R.id.widget_message).maxLines)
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
        val component = ComponentName(context, ReviewWidgetProvider::class.java)
        val info = context.packageManager.getReceiverInfo(component, PackageManager.GET_META_DATA)
        val update = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).setPackage(context.packageName)
        val receivers = context.packageManager.queryBroadcastReceivers(update, 0).map { it.activityInfo.name }

        assertFalse(info.exported)
        assertEquals(listOf(component.className), receivers)
        assertEquals(R.xml.widget_review_info, info.metaData.getInt(AppWidgetManager.META_DATA_APPWIDGET_PROVIDER))
    }

    @Test
    @Config(application = YanlisDefteriApplication::class)
    fun requestUpdateDrawsTheNumbersTheApplicationProvides() {
        val id = addWidget()

        ReviewWidgetProvider.requestUpdate(context)

        val deadline = System.currentTimeMillis() + 5_000
        do {
            shadowOf(Looper.getMainLooper()).idle()
        } while (!description(id).contains("Defterin boş") && System.currentTimeMillis() < deadline)
        assertTrue(description(id), description(id).contains("Defterin boş"))
    }

    @Test
    fun providerAsksForTheDayOfTheApplicationClock() {
        val owner = FixedDayOwner(context)
        addWidget()

        ReviewWidgetProvider().onReceive(owner, Intent(ReviewWidgetProvider.ACTION_REFRESH))

        val deadline = System.currentTimeMillis() + 5_000
        while (owner.asked == null && System.currentTimeMillis() < deadline) Thread.sleep(10)
        assertEquals(LocalDate.of(2030, 3, 4), owner.asked)
    }

    private inner class FixedDayOwner(
        base: Context,
    ) : ContextWrapper(base),
        WidgetSummaryOwner {
        @Volatile
        var asked: LocalDate? = null

        override val clock: Clock = Clock.fixed(Instant.parse("2030-03-04T12:00:00Z"), ZoneOffset.UTC)

        override val widgetSummarySource = WidgetSummarySource { day -> pending.also { asked = day } }

        override fun getApplicationContext(): Context = this
    }
}
