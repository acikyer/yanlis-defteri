package com.yanlisdefteri.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.yanlisdefteri.app.ui.home.HomeSource
import com.yanlisdefteri.app.ui.notebook.NotebookSource
import java.time.Clock

/** Gezinme grafiği ile dışarıdan gelen istekler (paylaşım, bildirim). */
@Composable
fun AppRoot(
    homeSource: HomeSource,
    notebookSource: NotebookSource,
    clock: Clock,
    capture: CaptureDependencies,
    resultsRequested: Boolean,
    onResultsHandled: () -> Unit,
    navController: NavHostController = rememberNavController(),
    destinations: NavGraphBuilder.(NavHostController) -> Unit = {},
) {
    AppNavHost(homeSource, notebookSource, clock, navController = navController) {
        val labelManually = { id: String -> it.openScreen(QuestionInfoRoute(id, openLesson = true)) }
        captureGraph(it, capture, { it.openScreen(ResultsRoute) }, labelManually)
        destinations(it)
    }
    // Grafik kurulmadan gezinilemez; bu yüzden gezinme sunucusundan sonra gelirler.
    SharedContentNavigator(capture.inbox, navController)
    LaunchedEffect(resultsRequested) {
        if (resultsRequested) {
            navController.openScreen(ResultsRoute)
            onResultsHandled()
        }
    }
}
