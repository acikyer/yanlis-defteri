package com.yanlisdefteri.app.e2e

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.review.reminder.EXTRA_OPEN_REVIEW
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.widget.WidgetDestination
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val LONG_AGO_DAYS = 400L

/** Verilen niyetle açma ve gün değiştirme yardımcılarının örnek kullanımı. */
@RunWith(AndroidJUnit4::class)
class AppLaunchE2eTest : AppE2eTest() {
    @Test
    fun widgetIntentOpensTheReview() {
        val context = ApplicationProvider.getApplicationContext<YanlisDefteriApplication>()

        launch(
            Intent(context, MainActivity::class.java)
                .setAction(WidgetDestination.REVIEW.action)
                .putExtra(EXTRA_OPEN_REVIEW, true),
        )

        waitText("Kâğıtta çöz, sonra kaydır ya da dokun")
        compose.onNodeWithText("Kâğıtta çöz, sonra kaydır ya da dokun").assertIsDisplayed()
    }

    @Test
    fun nothingIsDueOnADayBeforeTheNotebookWasStarted() {
        launchHome()
        waitText("Bugün tekrar edilecek")

        app.moveTo(app.today.minusDays(LONG_AGO_DAYS))
        launchHome()

        shown("Bugün tekrar yok")
        compose.onNodeWithText("Bugün tekrar yok").assertIsDisplayed()
    }

    @Test
    fun resetAfterMovingTheClockWritesTodaysNotebookWithItsReviewHistory() {
        val today = app.today
        val samples = app.samples(Seed.SMALL)
        val history = reviewDays()
        assertTrue(history.isNotEmpty())

        app.moveTo(today.minusDays(LONG_AGO_DAYS))
        runBlocking { app.reset(samples) }

        assertEquals(today, app.today)
        assertEquals(history, reviewDays())
    }

    private fun reviewDays() =
        runBlocking {
            app.data.reviews
                .observeEvents()
                .first()
                .map { it.date }
                .sorted()
        }
}
