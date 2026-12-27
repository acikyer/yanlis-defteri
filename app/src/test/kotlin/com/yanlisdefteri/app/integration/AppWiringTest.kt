package com.yanlisdefteri.app.integration

import android.appwidget.AppWidgetManager
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.widget.ReviewWidgetProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

private const val SETTLE_MILLIS = 2_000L

@RunWith(AndroidJUnit4::class)
class AppWiringTest {
    private val application = ApplicationProvider.getApplicationContext<YanlisDefteriApplication>()

    @Test
    fun widgetAddedToTheHomeScreenFollowsNotebookChanges() {
        val manager = AppWidgetManager.getInstance(application)
        val id = shadowOf(manager).createWidget(ReviewWidgetProvider::class.java, R.layout.widget_review)

        fun description() =
            shadowOf(manager)
                .getViewFor(id)
                .findViewById<View>(R.id.widget_review_area)
                .contentDescription
                ?.toString()
                .orEmpty()

        ReviewWidgetProvider.requestUpdate(application)
        awaitTrue { description().contains("Defterin boş") }
        // Açılışta kuyruğa giren yayınlar bitsin; aşağıdaki değişikliği yalnız izleme çizebilsin.
        val settled = System.currentTimeMillis() + SETTLE_MILLIS
        awaitTrue { System.currentTimeMillis() >= settled }

        runBlocking { application.container.data.addQuestion() }

        awaitTrue { description().isNotEmpty() && !description().contains("Defterin boş") }
        assertFalse(description().contains("Defterin boş"))
    }
}
