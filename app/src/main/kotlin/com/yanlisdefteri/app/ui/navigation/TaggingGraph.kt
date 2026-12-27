package com.yanlisdefteri.app.ui.navigation

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.yanlisdefteri.app.share.SharedQuestion
import com.yanlisdefteri.app.ui.tagging.TagPage
import com.yanlisdefteri.app.ui.tagging.TaggingGateway
import com.yanlisdefteri.app.ui.tagging.TaggingRoute
import com.yanlisdefteri.app.ui.tagging.TaggingViewModel

/** Kamera ekranı çekilen yolu bu ekranın `savedStateHandle["captured_photo_path"]` alanına yazar. */
fun NavGraphBuilder.taggingGraph(
    navController: NavController,
    gateway: TaggingGateway,
    onShare: suspend (SharedQuestion) -> Unit,
    onTakeSolutionPhoto: () -> Unit,
    onEditImage: (questionId: String) -> Unit,
) {
    composable<QuestionInfoRoute> { entry ->
        val route = entry.toRoute<QuestionInfoRoute>()
        val questionId = route.questionId
        val startPage = if (route.openLesson) TagPage.LESSON else TagPage.INFO

        // Çift dokunuşta ikinci olay, ekran artık önde değilken gelir ve yok sayılır.
        fun once(action: () -> Unit) {
            if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) action()
        }
        TaggingRoute(
            viewModel = viewModel(factory = TaggingViewModel.factory(gateway, questionId, startPage)),
            capturedPhotoPath = entry.savedStateHandle.getStateFlow<String?>(CAPTURED_PHOTO_PATH, null),
            onCapturedPhotoRead = { entry.savedStateHandle[CAPTURED_PHOTO_PATH] = null },
            // Hedefe göre kapatmak, çift dokunuşta alttaki ekranın da kapanmasını önler.
            onBack = { navController.popBackStack(entry.destination.id, inclusive = true) },
            onShare = onShare,
            onEditImage = { once { onEditImage(questionId) } },
            onTakeSolutionPhoto = { once(onTakeSolutionPhoto) },
            onDuplicate = { once { navController.navigate(DuplicateRoute(questionId, savedQuestion = true)) } },
        )
    }
}
