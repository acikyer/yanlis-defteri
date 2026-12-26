package com.yanlisdefteri.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.yanlisdefteri.app.paper.export.printPaper
import com.yanlisdefteri.app.review.OpenReviewEffect
import com.yanlisdefteri.app.review.asksForReview
import com.yanlisdefteri.app.review.dataReviewGraph
import com.yanlisdefteri.app.review.syncReviewReminder
import com.yanlisdefteri.app.ui.exam.DataExamSource
import com.yanlisdefteri.app.ui.exam.appExamGraph
import com.yanlisdefteri.app.ui.home.DataHomeSource
import com.yanlisdefteri.app.ui.navigation.AppNavHost
import com.yanlisdefteri.app.ui.navigation.HomeRoute
import com.yanlisdefteri.app.ui.navigation.TopicsSources
import com.yanlisdefteri.app.ui.navigation.outputGraph
import com.yanlisdefteri.app.ui.navigation.topicsDestinations
import com.yanlisdefteri.app.ui.notebook.DataNotebookSource
import com.yanlisdefteri.app.ui.theme.ThemedApp
import com.yanlisdefteri.app.widget.OpenCameraEffect
import com.yanlisdefteri.app.widget.asksForCamera
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var reviewRequested by mutableStateOf(false)
    private var cameraRequested by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as YanlisDefteriApplication
        val container = app.container
        reviewRequested = savedInstanceState == null && intent.asksForReview()
        cameraRequested = savedInstanceState == null && intent.asksForCamera()
        lifecycleScope.launch { syncReviewReminder(app, app) }
        val homeSource = DataHomeSource(container.data, container.curriculum, container.clock)
        val notebookSource = DataNotebookSource(container.data, container.curriculum)
        val examSource = DataExamSource(container.data, container.curriculum)
        val topicsSources = TopicsSources(container.curriculum, container.data.questions.observeEntries())
        setContent {
            ThemedApp(container.themePreference) {
                val navController = rememberNavController()
                AppNavHost(homeSource, notebookSource, container.clock, navController = navController) { controller ->
                    dataReviewGraph(app, app, container.clock, { controller.popBackStack<HomeRoute>(inclusive = false) }) {
                        controller.popBackStack()
                    }
                    appExamGraph(controller, examSource)
                    topicsDestinations(controller, topicsSources)
                    settingsDestinations(controller, app)
                    outputGraph(controller, container.paper, container.scannedQuestions) { printPaper(this@MainActivity, it) }
                }
                OpenReviewEffect(navController, reviewRequested) { reviewRequested = false }
                OpenCameraEffect(navController, cameraRequested) { cameraRequested = false }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.asksForReview()) reviewRequested = true
        if (intent.asksForCamera()) cameraRequested = true
    }
}
