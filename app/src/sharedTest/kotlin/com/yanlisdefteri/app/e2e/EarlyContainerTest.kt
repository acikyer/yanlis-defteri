package com.yanlisdefteri.app.e2e

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.AppContainer
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.testing.seed.SeededApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

/** Uygulama açılışta kabı kurmuş olsa da test verisi yazılabilmeli. */
@RunWith(AndroidJUnit4::class)
class EarlyContainerTest {
    private val application get() = ApplicationProvider.getApplicationContext<YanlisDefteriApplication>()
    private lateinit var early: AppContainer

    @get:Rule(order = 0)
    val startedApp =
        object : ExternalResource() {
            override fun before() {
                early = application.container
                runBlocking {
                    early.data.settings.settings
                        .first()
                    early.data.questions
                        .observeTeacherList()
                        .first()
                }
                application.reviewGateway
            }
        }

    @get:Rule(order = 1)
    val app = SeededApp()

    @Test
    fun seededContainerReplacesTheEarlyOne() {
        assertNotSame(early, app.container)
        assertSame(app.container, application.container)
        assertSame(app.container.clock, application.clock)
        runBlocking {
            app.data.settings.settings
                .first()
        }
        assertEquals(app.entries.size, app.ids.size)
    }
}
