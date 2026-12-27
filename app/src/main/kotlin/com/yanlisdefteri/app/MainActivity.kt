package com.yanlisdefteri.app

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.yanlisdefteri.app.paper.export.printPaper
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import com.yanlisdefteri.app.review.OpenReviewEffect
import com.yanlisdefteri.app.review.asksForReview
import com.yanlisdefteri.app.review.dataReviewGraph
import com.yanlisdefteri.app.review.syncReviewReminder
import com.yanlisdefteri.app.share.ShareResult
import com.yanlisdefteri.app.ui.exam.DataExamSource
import com.yanlisdefteri.app.ui.exam.appExamGraph
import com.yanlisdefteri.app.ui.home.DataHomeSource
import com.yanlisdefteri.app.ui.navigation.AppRoot
import com.yanlisdefteri.app.ui.navigation.HomeRoute
import com.yanlisdefteri.app.ui.navigation.OpenQueueEffect
import com.yanlisdefteri.app.ui.navigation.ReleaseCorrectionCaches
import com.yanlisdefteri.app.ui.navigation.TopicsSources
import com.yanlisdefteri.app.ui.navigation.correctionGraph
import com.yanlisdefteri.app.ui.navigation.outputGraph
import com.yanlisdefteri.app.ui.navigation.topicsDestinations
import com.yanlisdefteri.app.ui.notebook.DataNotebookSource
import com.yanlisdefteri.app.ui.theme.ThemedApp
import com.yanlisdefteri.app.widget.OpenCameraEffect
import com.yanlisdefteri.app.widget.asksForCamera
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val app get() = application as YanlisDefteriApplication
    private val container get() = app.container
    private var resultsRequested by mutableStateOf(false)
    private var queueRequested by mutableStateOf(false)
    private var reviewRequested by mutableStateOf(false)
    private var cameraRequested by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch { syncReviewReminder(app, app) }
        val homeSource = DataHomeSource(container.data, container.curriculum, container.clock)
        val notebookSource = DataNotebookSource(container.data, container.curriculum)
        val examSource = DataExamSource(container.data, container.curriculum)
        val topicsSources = TopicsSources(container.curriculum, container.data.questions.observeEntries())
        val capture = container.capture
        // Ekran döndüğünde aynı istek ikinci kez işlenmesin.
        if (savedInstanceState == null) handle(intent)
        setContent {
            ThemedApp(container.themePreference) {
                val navController = rememberNavController()
                ReleaseCorrectionCaches(navController, container.correction)
                AppRoot(
                    homeSource = homeSource,
                    notebookSource = notebookSource,
                    clock = container.clock,
                    capture = capture,
                    resultsRequested = resultsRequested,
                    onResultsHandled = { resultsRequested = false },
                    navController = navController,
                ) { controller ->
                    dataReviewGraph(app, app, container.clock, { controller.popBackStack<HomeRoute>(inclusive = false) }) {
                        controller.popBackStack()
                    }
                    correctionGraph(controller, container.correction)
                    appExamGraph(controller, examSource)
                    topicsDestinations(controller, topicsSources)
                    settingsDestinations(controller, app)
                    outputGraph(controller, container.paper, container.scannedQuestions) { printPaper(this@MainActivity, it) }
                }
                OpenQueueEffect(navController, queueRequested) { queueRequested = false }
                OpenReviewEffect(navController, reviewRequested) { reviewRequested = false }
                OpenCameraEffect(navController, cameraRequested) { cameraRequested = false }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        when (container.capture.inbox.accept(intent, referrer)) {
            ShareResult.UNREADABLE -> Toast.makeText(this, R.string.share_unreadable, Toast.LENGTH_LONG).show()
            ShareResult.IGNORED -> openRequested(intent)
            ShareResult.ACCEPTED -> Unit
        }
    }

    private fun openRequested(intent: Intent) {
        when (notificationDestination(intent)) {
            ProcessingNotifications.DESTINATION_RESULTS -> resultsRequested = true
            ProcessingNotifications.DESTINATION_QUEUE -> queueRequested = true
        }
        if (intent.asksForReview()) reviewRequested = true
        if (intent.asksForCamera()) cameraRequested = true
    }

    // Son uygulamalardan dönüşte eski bildirim isteği yeniden teslim edilir.
    private fun notificationDestination(intent: Intent): String? =
        intent
            .takeIf { it.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0 }
            ?.getStringExtra(ProcessingNotifications.EXTRA_DESTINATION)
}
