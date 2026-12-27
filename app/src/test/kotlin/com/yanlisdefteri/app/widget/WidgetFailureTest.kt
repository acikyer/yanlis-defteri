package com.yanlisdefteri.app.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.R
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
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

    private fun warnings() = ShadowLog.getLogs().count { it.msg == "Widget izleme durdu" }

    @Test
    fun aSourceThatCannotBeBuiltIsLoggedAndRetriedOnTheNextTrigger() =
        runTest {
            var attempts = 0
            val follower =
                follower {
                    attempts++
                    error("kurulamadı")
                }

            repeat(2) {
                follower.follow()
                advanceUntilIdle()
            }

            assertEquals(2, attempts)
            assertEquals(2, warnings())
            assertEquals(emptyList<Throwable>(), uncaught)
        }

    @Test
    fun aFailingRefreshBroadcastDoesNotEscape() =
        runTest {
            val context =
                object : ContextWrapper(application) {
                    override fun getApplicationContext(): Context = this

                    override fun sendBroadcast(intent: Intent): Unit = throw SecurityException("yayın yok")
                }

            follower(context) { flowOf(1) }.follow()
            advanceUntilIdle()

            assertEquals(1, warnings())
            assertEquals(emptyList<Throwable>(), uncaught)
        }

    @Test
    fun theWidgetSaysItCannotReadWhenTheSourceCannotBeBuilt() {
        ReviewWidgetProvider().onReceive(application, Intent(ReviewWidgetProvider.ACTION_REFRESH))

        val manager = shadowOf(AppWidgetManager.getInstance(application))
        val expected = application.getString(R.string.widget_unavailable)
        val deadline = System.currentTimeMillis() + TIMEOUT_MILLIS
        var shown = ""
        while (shown != expected && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            val view = manager.getViewFor(widgetId).findViewById<View>(R.id.widget_message) as TextView
            shown = view.text.toString()
            Thread.yield()
        }
        assertEquals(expected, shown)
    }

    private companion object {
        const val TIMEOUT_MILLIS = 5_000L
    }
}
