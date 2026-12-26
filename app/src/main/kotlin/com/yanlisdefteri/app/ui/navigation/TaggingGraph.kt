package com.yanlisdefteri.app.ui.navigation

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.yanlisdefteri.app.ui.tagging.TaggingGateway
import com.yanlisdefteri.app.ui.tagging.TaggingRoute
import com.yanlisdefteri.app.ui.tagging.TaggingViewModel

private const val CAPTURED_PHOTO_PATH = "captured_photo_path"

/** Kamera ekranı çekilen yolu bu ekranın `savedStateHandle["captured_photo_path"]` alanına yazar. */
fun NavGraphBuilder.taggingGraph(
    navController: NavController,
    gateway: TaggingGateway,
    onShare: (questionId: Long) -> Unit,
    onTakeSolutionPhoto: () -> Unit,
) {
    composable<QuestionInfoRoute> { entry ->
        val questionId = entry.toRoute<QuestionInfoRoute>().questionId
        TaggingRoute(
            viewModel = viewModel(factory = TaggingViewModel.factory(gateway, questionId)),
            capturedPhotoPath = entry.savedStateHandle.getStateFlow<String?>(CAPTURED_PHOTO_PATH, null),
            onCapturedPhotoRead = { entry.savedStateHandle[CAPTURED_PHOTO_PATH] = null },
            // Hedefe göre kapatmak, çift dokunuşta alttaki ekranın da kapanmasını önler.
            onBack = { navController.popBackStack(entry.destination.id, inclusive = true) },
            onShare = { onShare(questionId) },
            onTakeSolutionPhoto = onTakeSolutionPhoto,
        )
    }
}
