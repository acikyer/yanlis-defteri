package com.yanlisdefteri.app.integration

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.ui.navigation.AppNavHost
import com.yanlisdefteri.app.ui.report.ReportRoute
import com.yanlisdefteri.app.ui.report.ReportsRoute
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.app.widget.ReviewWidgetProvider
import com.yanlisdefteri.app.widget.WidgetDestination
import com.yanlisdefteri.app.widget.WidgetLaunchEffect
import com.yanlisdefteri.app.widget.WidgetLaunchViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

private const val SETTLE_MILLIS = 2_000L

@RunWith(AndroidJUnit4::class)
class AppWiringTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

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
    }

    @Test
    fun reportRoutesAreReachableInTheAppGraph() {
        lateinit var navController: NavHostController
        compose.setContent {
            navController = rememberNavController()
            YanlisDefteriTheme {
                AppNavHost(application.container.reportDependencies, navController = navController)
            }
        }

        compose.runOnUiThread { navController.navigate(ReportsRoute) }
        compose.onNodeWithText("Haftalık karneler").assertIsDisplayed()

        compose.runOnUiThread { navController.navigate(ReportRoute("2026-12-21")) }
        compose.waitUntil(5_000) {
            navController.currentBackStackEntry
                ?.destination
                ?.route
                ?.contains("ReportRoute") == true
        }
    }

    @Test
    fun mainActivityTakesTheDestinationFromItsIntentOnce() {
        val tap = Intent(application, MainActivity::class.java).setAction(WidgetDestination.CAMERA.action)

        val first = Robolectric.buildActivity(MainActivity::class.java, tap).create()
        assertEquals(
            WidgetDestination.CAMERA,
            first
                .get()
                .widgetLaunches.pending.value,
        )
        first.newIntent(Intent(tap).setAction(WidgetDestination.REVIEW.action))
        assertEquals(
            WidgetDestination.REVIEW,
            first
                .get()
                .widgetLaunches.pending.value,
        )

        val restored = Robolectric.buildActivity(MainActivity::class.java, tap).create(Bundle())
        assertNull(
            restored
                .get()
                .widgetLaunches.pending.value,
        )
    }

    @Test
    fun widgetTapIsDeliveredOnce() {
        val launches = WidgetLaunchViewModel()
        val opened = mutableListOf<WidgetDestination>()
        compose.setContent { WidgetLaunchEffect(launches) { opened += it } }
        val tap = Intent(WidgetDestination.CAMERA.action)

        launches.onCreate(tap, restored = false)
        compose.waitForIdle()
        launches.onCreate(tap, restored = true)
        launches.onNewIntent(Intent(tap).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY))
        launches.onNewIntent(Intent(Intent.ACTION_MAIN))
        compose.waitForIdle()

        assertEquals(listOf(WidgetDestination.CAMERA), opened)
        assertNull(launches.pending.value)

        launches.onNewIntent(Intent(WidgetDestination.REVIEW.action))
        compose.waitForIdle()
        assertEquals(listOf(WidgetDestination.CAMERA, WidgetDestination.REVIEW), opened)
    }
}
