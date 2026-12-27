package com.yanlisdefteri.app.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Looper
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.R
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.time.Clock

/** Widget kaynağı kurulamayan uygulama. */
class BrokenSourceApplication :
    Application(),
    WidgetSummaryOwner {
    override val widgetSummarySource: WidgetSummarySource get() = error("kurulamadı")
    override val clock: Clock = Clock.systemUTC()
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(application = BrokenSourceApplication::class)
class WidgetFailureTest {
    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val uncaught = mutableListOf<Throwable>()
    private var widgetId = 0

    @Before
    fun addWidget() {
        widgetId =
            shadowOf(AppWidgetManager.getInstance(application))
                .createWidget(ReviewWidgetProvider::class.java, R.layout.widget_review)
    }

    private fun TestScope.follower(
        context: Context = application,
        changes: () -> Flow<*>,
    ) = WidgetFollower(context, CoroutineScope(coroutineContext + SupervisorJob() + handler), changes)

    private val handler = CoroutineExceptionHandler { _, error -> uncaught += error }

    private fun logged(message: String) = ShadowLog.getLogs().count { it.msg == message }

    private fun refreshes() = shadowOf(application).broadcastIntents.count { it.action == ReviewWidgetProvider.ACTION_REFRESH }

    @Test
    fun aSourceThatFailsToBuildAtFirstIsRetriedAndTheWidgetRefreshes() =
        runTest {
            var attempts = 0
            val before = refreshes()

            follower {
                if (++attempts == 1) error("kurulamadı")
                flowOf(1)
            }.follow()
            advanceUntilIdle()

            assertEquals(2, attempts)
            assertEquals(1, refreshes() - before)
            assertEquals(1, logged("Widget değişiklikleri izlenemedi"))
            assertEquals(emptyList<Throwable>(), uncaught)
        }

    @Test
    fun aFailingRefreshBroadcastDoesNotStopTheWatch() =
        runTest {
            var sends = 0
            val context =
                object : ContextWrapper(application) {
                    override fun getApplicationContext(): Context = this

                    override fun sendBroadcast(intent: Intent) {
                        if (++sends == 1) throw SecurityException("yayın yok")
                        super.sendBroadcast(intent)
                    }
                }
            val before = refreshes()
            val changes =
                flow {
                    emit(1)
                    delay(REFRESH_DELAY_MILLIS * 2)
                    emit(2)
                }

            follower(context) { changes }.follow()
            advanceUntilIdle()

            assertEquals(2, sends)
            assertEquals(1, refreshes() - before)
            assertEquals(1, logged("Widget yenilenemedi"))
            assertEquals(emptyList<Throwable>(), uncaught)
        }

    @Test
    fun aFollowWithoutWidgetsStartsNoJobSoTheNextOneIsNotLost() =
        runTest {
            var present = false
            val context =
                object : ContextWrapper(application) {
                    override fun getPackageName(): String = if (present) application.packageName else "widgetsiz.ornek"
                }
            val scope = CoroutineScope(coroutineContext + SupervisorJob() + handler)
            var attempts = 0
            val follower =
                WidgetFollower(context, scope) {
                    attempts++
                    flowOf(1)
                }

            follower.follow()
            assertEquals(
                0,
                scope.coroutineContext.job.children
                    .count(),
            )
            present = true
            follower.follow()
            advanceUntilIdle()

            assertEquals(1, attempts)
        }

    @Test
    fun theWidgetSaysItCannotReadWhenTheSourceCannotBeBuilt() {
        ReviewWidgetProvider().onReceive(application, Intent(ReviewWidgetProvider.ACTION_REFRESH))

        val manager = shadowOf(AppWidgetManager.getInstance(application))
        val message = application.getString(R.string.widget_unavailable)
        val expected = "${application.getString(R.string.app_name)}. $message"
        val deadline = System.currentTimeMillis() + TIMEOUT_MILLIS
        var shown: String? = null
        // Boyut bilinmeyince metinsiz dar görünüm çizilir; ilk yerleşimde de açıklama yoktur.
        while (shown != expected && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            val area = manager.getViewFor(widgetId).findViewById<View>(R.id.widget_review_area)
            shown = area.contentDescription?.toString()
            Thread.yield()
        }
        assertEquals(expected, shown)
    }

    private companion object {
        const val TIMEOUT_MILLIS = 5_000L
    }
}
