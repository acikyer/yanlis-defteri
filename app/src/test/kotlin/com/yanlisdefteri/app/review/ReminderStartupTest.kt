package com.yanlisdefteri.app.review

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.review.reminder.REMINDER_WORK
import com.yanlisdefteri.app.review.reminder.ReviewDependencies
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class ReminderStartupTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun openingTheAppSchedulesTheReminderFromStoredSettings() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)

        ActivityScenario.launch(MainActivity::class.java).use {
            val works =
                runBlocking {
                    withTimeout(10_000) {
                        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(REMINDER_WORK).first { it.isNotEmpty() }
                    }
                }

            assertEquals(1, works.size)
        }
    }

    @Test
    fun unreadableSettingsDoNotEscape() {
        var reads = 0
        val dependencies =
            object : ReviewDependencies {
                override val reviewGateway = FakeReviewGateway(emptyList())
                override val reviewSettingsGateway =
                    object : ReviewSettingsGateway {
                        override val settings: Flow<ReviewSettings> =
                            flow {
                                reads++
                                throw IOException("okunamadı")
                            }

                        override suspend fun save(settings: ReviewSettings) = throw IOException("yazılamadı")
                    }
            }

        runBlocking { syncReviewReminder(context, dependencies) }

        assertEquals(1, reads)
    }
}
