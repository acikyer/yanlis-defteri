package com.yanlisdefteri.app.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class WidgetRefresherTest {
    private val application = ApplicationProvider.getApplicationContext<Application>()

    private fun refreshes() = shadowOf(application).broadcastIntents.count { it.action == ReviewWidgetProvider.ACTION_REFRESH }

    private suspend fun changeRepeatedly() {
        refreshWidgetsOnChange(
            application,
            flow {
                repeat(5) {
                    emit(it)
                    delay(REFRESH_DELAY_MILLIS / 5)
                }
            },
        )
    }

    @Test
    fun rapidChangesSendOneRefresh() =
        runTest {
            shadowOf(AppWidgetManager.getInstance(application))
                .createWidget(ReviewWidgetProvider::class.java, R.layout.widget_review)
            val before = refreshes()

            changeRepeatedly()

            assertEquals(1, refreshes() - before)
        }

    @Test
    fun noRefreshWithoutWidgets() =
        runTest {
            changeRepeatedly()

            assertEquals(0, refreshes())
        }

    @Test
    fun failingSourceIsRetriedWithGrowingDelays() =
        runTest {
            val attempts = mutableListOf<Long>()
            val source =
                flow {
                    attempts += currentTime
                    if (attempts.size < 4) throw IOException("okunamadı")
                    emit(attempts.size)
                }

            assertEquals(4, source.retryWithBackoff().first())
            assertEquals(listOf(0L, 1_000L, 3_000L, 7_000L), attempts)
        }

    @Test
    fun cancellationIsNotRetried() =
        runTest {
            var attempts = 0
            val source =
                flow<Int> {
                    attempts++
                    throw CancellationException("iptal")
                }

            val failure = runCatching { source.retryWithBackoff().first() }.exceptionOrNull()

            assertEquals("iptal", failure?.message)
            assertEquals(1, attempts)
        }
}
