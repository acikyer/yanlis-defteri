package com.yanlisdefteri.app.ui.navigation

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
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
    onEdited: (questionId: String) -> Unit,
    onSplit: () -> Unit,
) {
    composable<EditRoute> { entry ->
        val route = entry.toRoute<EditRoute>()
        EditDestination(
            viewModel = viewModel(factory = EditViewModel.factory(gateway, route.questionId)),
            onBack = { entry.ifOnTop { navController.popBackStack() } },
            onCrop = { photoId ->
                entry.ifOnTop { navController.navigate(CropRoute(photoId, route.questionId)) }
            },
            onEdited = { entry.ifOnTop { onEdited(route.questionId) } },
        )
    }
    composable<CropRoute> { entry ->
        val route = entry.toRoute<CropRoute>()
        CropDestination(
            viewModel = viewModel(factory = CropViewModel.factory(gateway, route.photoId, route.questionId)),
            onClose = { entry.ifOnTop { navController.popBackStack() } },
            onSplit = { entry.ifOnTop(onSplit) },
        )
    }
}

// Geçiş sürerken gelen ikinci dokunuş alttaki ekranı da kapatmasın ya da aynı ekranı yeniden açmasın.
private fun NavBackStackEntry.ifOnTop(action: () -> Unit) {
    if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) action()
}
