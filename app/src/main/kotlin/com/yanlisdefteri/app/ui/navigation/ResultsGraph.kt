package com.yanlisdefteri.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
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
    onEdit: (questionId: Long) -> Unit,
    onRetake: (photoId: Long) -> Unit,
    onSplit: (photoId: Long) -> Unit,
    onSaved: () -> Unit,
) {
    composable<ResultsRoute> {
        ResultsDestination(
            viewModel = viewModel(factory = ResultsViewModel.factory(gateway)),
            navController = navController,
            onEdit = onEdit,
            onRetake = onRetake,
            onSplit = onSplit,
            onSaved = onSaved,
        )
    }
    composable<DuplicateRoute> { entry ->
        val questionId = entry.toRoute<DuplicateRoute>().questionId
        DuplicateDestination(viewModel(factory = DuplicateViewModel.factory(gateway, questionId)), navController)
    }
}

@Composable
private fun ResultsDestination(
    viewModel: ResultsViewModel,
    navController: NavController,
    onEdit: (Long) -> Unit,
    onRetake: (Long) -> Unit,
    onSplit: (Long) -> Unit,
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
                onBack = { if (!navController.popBackStack<HomeRoute>(inclusive = false)) navController.popBackStack() },
                onEdit = onEdit,
                onDuplicate = { navController.navigate(DuplicateRoute(it)) { launchSingleTop = true } },
                onRetake = onRetake,
                onKeepAnyway = viewModel::keepAnyway,
                onSplit = onSplit,
                onSave = viewModel::save,
                onRetry = viewModel::retry,
            ),
    )
}

@Composable
private fun DuplicateDestination(
    viewModel: DuplicateViewModel,
    navController: NavController,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Adıyla çıkmak, çift dokunuşta alttaki ekranın da kapanmasını önler.
    val close: () -> Unit = { navController.popBackStack<DuplicateRoute>(inclusive = true) }
    LaunchedEffect(state.closed) {
        if (state.closed) close()
    }
    DuplicateScreen(
        state = state,
        actions =
            DuplicateActions(
                onBack = close,
                onDiscardNew = viewModel::discardNew,
                onKeepBoth = viewModel::keepBoth,
                onRetry = viewModel::retry,
            ),
    )
}
