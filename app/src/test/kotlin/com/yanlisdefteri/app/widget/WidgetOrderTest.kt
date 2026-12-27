package com.yanlisdefteri.app.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowBroadcastPendingResult
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class WidgetOrderTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = AppWidgetManager.getInstance(context)
    private val today = LocalDate.of(2026, 12, 25)
    private val newer = WidgetSummary(dueCount = 6, dailyGoal = 10, doneToday = 4, notebookEmpty = false)
    private val older = newer.copy(dueCount = 7, doneToday = 3)
    private val newerDescription = "6. Bugünkü tekrar. 10 sorudan 4’ü bitti"

    private fun addWidget(): Int = shadowOf(manager).createWidget(ReviewWidgetProvider::class.java, R.layout.widget_review)

    private fun description(id: Int): String {
        shadowOf(Looper.getMainLooper()).idle()
        return shadowOf(manager)
            .getViewFor(id)
            .findViewById<View>(R.id.widget_review_area)
            .contentDescription
            ?.toString()
            .orEmpty()
    }

    @Test
    fun slowOlderReadDoesNotOverwriteNewerNumbers() =
        runTest {
            val id = addWidget()
            val gate = CompletableDeferred<WidgetSummary>()
            val slow = launch(UnconfinedTestDispatcher(testScheduler)) { updateReviewWidgets(context, { gate.await() }, today) }

            updateReviewWidgets(context, { newer }, today)
            gate.complete(older)
            slow.join()

            assertEquals(newerDescription, description(id))
        }

    @Test
    fun lateProviderRequestDoesNotOverwriteNewerNumbers() =
        runTest {
            val id = addWidget()
            val gate = CompletableDeferred<WidgetSummary>()
            val newerDrawn = CountDownLatch(1)
            val receiver = ReviewWidgetProvider()
            val pendingResult = attachPendingResult(receiver)

            receiver.onReceive(GatedOwner(context, gate, newerDrawn), Intent(ReviewWidgetProvider.ACTION_REFRESH))
            updateReviewWidgets(context, { newer }, today)
            newerDrawn.countDown()
            gate.complete(older)
            Shadow.extract<ShadowBroadcastPendingResult>(pendingResult).future.get(5, TimeUnit.SECONDS)

            assertEquals(newerDescription, description(id))
        }

    // Doğrudan onReceive çağrısında goAsync null döner; bitişi beklemek için sonuç elle takılır.
    private fun attachPendingResult(receiver: BroadcastReceiver): BroadcastReceiver.PendingResult {
        val result =
            ReflectionHelpers.callStaticMethod<BroadcastReceiver.PendingResult>(
                ShadowBroadcastPendingResult::class.java,
                "create",
                ClassParameter.from(Int::class.javaPrimitiveType, 0),
                ClassParameter.from(String::class.java, null),
                ClassParameter.from(Bundle::class.java, null),
                ClassParameter.from(Boolean::class.javaPrimitiveType, false),
            )
        ReflectionHelpers.callInstanceMethod<Unit>(
            receiver,
            "setPendingResult",
            ClassParameter.from(BroadcastReceiver.PendingResult::class.java, result),
        )
        return result
    }

    private class GatedOwner(
        base: Context,
        gate: CompletableDeferred<WidgetSummary>,
        newerDrawn: CountDownLatch,
    ) : ContextWrapper(base),
        WidgetSummaryOwner {
        override val clock: Clock = BackgroundGatedClock(newerDrawn)

        override val widgetSummarySource = WidgetSummarySource { gate.await() }

        override fun getApplicationContext(): Context = this
    }

    // Korutin yeni çizimden önce başlayıp eksik istek numarasını şansa gizlemesin.
    private class BackgroundGatedClock(
        private val newerDrawn: CountDownLatch,
    ) : Clock() {
        private val testThread = Thread.currentThread()
        private val fixed = fixed(Instant.parse("2026-12-25T12:00:00Z"), ZoneOffset.UTC)

        override fun instant(): Instant {
            if (Thread.currentThread() != testThread) newerDrawn.await(5, TimeUnit.SECONDS)
            return fixed.instant()
        }

        override fun getZone(): ZoneId = fixed.zone

        override fun withZone(zone: ZoneId): Clock = fixed.withZone(zone)
    }
}
