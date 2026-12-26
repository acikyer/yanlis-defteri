package com.yanlisdefteri.app.ui.navigation

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.yanlisdefteri.app.ui.edit.CropDestination
import com.yanlisdefteri.app.ui.edit.CropViewModel
import com.yanlisdefteri.app.ui.edit.EditDestination
import com.yanlisdefteri.app.ui.edit.EditGateway
import com.yanlisdefteri.app.ui.edit.EditViewModel

fun NavGraphBuilder.editGraph(
    navController: NavController,
    gateway: EditGateway,
    onEdited: (questionId: Long) -> Unit,
    onSplit: () -> Unit,
) {
    composable<EditRoute> { entry ->
        val route = entry.toRoute<EditRoute>()
        EditDestination(
            viewModel = viewModel(factory = EditViewModel.factory(gateway, route.questionId)),
            onBack = { navController.popBackStack() },
            onCrop = { photoId ->
                navController.navigate(CropRoute(photoId, route.questionId)) { launchSingleTop = true }
            },
            onEdited = { onEdited(route.questionId) },
        )
    }
    composable<CropRoute> { entry ->
        val route = entry.toRoute<CropRoute>()
        CropDestination(
            viewModel = viewModel(factory = CropViewModel.factory(gateway, route.photoId, route.questionId)),
            onClose = { navController.popBackStack() },
            onSplit = onSplit,
        )
    }
}
