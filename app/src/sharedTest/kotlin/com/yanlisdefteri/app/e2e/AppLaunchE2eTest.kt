package com.yanlisdefteri.app.e2e

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.review.reminder.EXTRA_OPEN_REVIEW
import com.yanlisdefteri.app.widget.WidgetDestination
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
}
