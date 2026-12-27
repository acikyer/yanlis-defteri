package com.yanlisdefteri.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.yanlisdefteri.app.ui.results.DuplicateActions
import com.yanlisdefteri.app.ui.results.DuplicateScreen
import com.yanlisdefteri.app.ui.results.DuplicateViewModel
import com.yanlisdefteri.app.ui.results.ResultsActions
import com.yanlisdefteri.app.ui.results.ResultsGateway
import com.yanlisdefteri.app.ui.results.ResultsScreen
import com.yanlisdefteri.app.ui.results.ResultsViewModel

@Suppress("LongParameterList")
fun NavGraphBuilder.resultsGraph(
    navController: NavController,
    gateway: ResultsGateway,
    onEdit: (questionId: String) -> Unit,
    onRetake: (photoId: String) -> Unit,
    onSplit: (photoId: String) -> Unit,
    onSaved: () -> Unit,
) {
    composable<ResultsRoute> { entry ->
        ResultsDestination(
            entry = entry,
            viewModel = viewModel(factory = ResultsViewModel.factory(gateway)),
            navController = navController,
            onEdit = onEdit,
            onRetake = onRetake,
            onSplit = onSplit,
            onSaved = onSaved,
        )
    }
    composable<DuplicateRoute> { entry ->
        val route = entry.toRoute<DuplicateRoute>()
        val factory = DuplicateViewModel.factory(gateway, route.questionId, route.savedQuestion)
        DuplicateDestination(entry, viewModel(factory = factory), navController, onNotebook = onSaved)
    }
}

@Composable
private fun ResultsDestination(
    entry: NavBackStackEntry,
    viewModel: ResultsViewModel,
    navController: NavController,
    onEdit: (String) -> Unit,
    onRetake: (String) -> Unit,
    onSplit: (String) -> Unit,
    onSaved: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) {
        if (state.saved) {
            onSaved()
            viewModel.consumeSaved()
        }
    }
    ResultsScreen(
        state = state,
        actions =
            ResultsActions(
                onBack = { entry.whenResumed { navController.backToHome() } },
                onEdit = { entry.whenResumed { onEdit(it) } },
                onDuplicate = { entry.whenResumed { navController.navigate(DuplicateRoute(it)) { launchSingleTop = true } } },
                onRetake = { entry.whenResumed { onRetake(it) } },
                onKeepAnyway = viewModel::keepAnyway,
                onRetryPhoto = viewModel::retryPhoto,
                onDiscardPhoto = viewModel::discardPhoto,
                onSplit = { entry.whenResumed { onSplit(it) } },
                onSave = viewModel::save,
                onRetry = viewModel::retry,
            ),
    )
}

@Composable
private fun DuplicateDestination(
    entry: NavBackStackEntry,
    viewModel: DuplicateViewModel,
    navController: NavController,
    onNotebook: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Adıyla çıkmak, çift dokunuşta alttaki ekranın da kapanmasını önler.
    val close: () -> Unit = { navController.popBackStack<DuplicateRoute>(inclusive = true) }
    LaunchedEffect(state.closed) {
        if (state.removed) {
            // Silinen sorunun bilgi ekranı sekme yığınında saklanıp geri gelmesin.
            navController.popBackStack<QuestionInfoRoute>(inclusive = true)
            onNotebook()
        } else if (state.closed) {
            close()
        }
    }
    DuplicateScreen(
        state = state,
        actions =
            DuplicateActions(
                onBack = { entry.whenResumed(close) },
                onDiscardNew = viewModel::discardNew,
                onKeepBoth = viewModel::keepBoth,
                onRetry = viewModel::retry,
            ),
    )
}

// Geçiş sürerken gelen ikinci dokunuş yok sayılır.
private fun NavBackStackEntry.whenResumed(action: () -> Unit) {
    if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) action()
}

private fun NavController.backToHome() {
    val hasHome =
        try {
            getBackStackEntry<HomeRoute>()
            true
        } catch (_: IllegalArgumentException) {
            false
        }
    if (hasHome) popBackStack<HomeRoute>(inclusive = false) else popBackStack()
}
