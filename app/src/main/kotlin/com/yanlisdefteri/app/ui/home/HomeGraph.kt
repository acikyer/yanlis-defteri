package com.yanlisdefteri.app.ui.home

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.yanlisdefteri.app.ui.navigation.A4Route
import com.yanlisdefteri.app.ui.navigation.CameraRoute
import com.yanlisdefteri.app.ui.navigation.CardReviewRoute
import com.yanlisdefteri.app.ui.navigation.ExamSetupRoute
import com.yanlisdefteri.app.ui.navigation.GalleryRoute
import com.yanlisdefteri.app.ui.navigation.HomeRoute
import com.yanlisdefteri.app.ui.navigation.NotebookRoute
import com.yanlisdefteri.app.ui.navigation.QrScanRoute
import com.yanlisdefteri.app.ui.navigation.QueueRoute
import com.yanlisdefteri.app.ui.navigation.ResultsRoute
import com.yanlisdefteri.app.ui.navigation.SettingsRoute
import com.yanlisdefteri.app.ui.navigation.openBackupPicker
import com.yanlisdefteri.app.ui.navigation.openScreen
import com.yanlisdefteri.app.ui.navigation.openTab

fun NavGraphBuilder.homeGraph(
    navController: NavHostController,
    source: HomeSource,
) {
    composable<HomeRoute> {
        val viewModel = viewModel { HomeViewModel(source) }
        val state by viewModel.state.collectAsStateWithLifecycle()
        HomeScreen(state, homeActions(navController, viewModel::retry, viewModel::dismissCorruptDatabase))
    }
}

private fun homeActions(
    navController: NavHostController,
    onRetry: () -> Unit,
    onDismissCorrupt: (String) -> Unit,
) = HomeActions(
    onTakePhoto = { navController.openScreen(CameraRoute()) },
    onOpenGallery = { navController.openScreen(GalleryRoute) },
    onScanQr = { navController.openScreen(QrScanRoute) },
    onOpenSettings = { navController.openScreen(SettingsRoute) },
    onRestoreBackup = { navController.openBackupPicker() },
    onOpenQueue = { navController.openScreen(QueueRoute) },
    onOpenResults = { navController.openScreen(ResultsRoute) },
    onMakeA4 = { navController.openTab(A4Route()) },
    onReview = { navController.openScreen(CardReviewRoute) },
    onOpenTopic = { navController.openScreen(NotebookRoute(topicId = it)) },
    onStartExam = { navController.openScreen(ExamSetupRoute) },
    onRetry = onRetry,
    onDismissCorrupt = onDismissCorrupt,
)
