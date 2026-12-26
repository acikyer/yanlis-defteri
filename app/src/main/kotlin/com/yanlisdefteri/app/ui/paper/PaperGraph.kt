package com.yanlisdefteri.app.ui.paper

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.yanlisdefteri.app.paper.PaperPdf
import com.yanlisdefteri.app.ui.navigation.A4Route
import com.yanlisdefteri.app.ui.navigation.PaperPreviewRoute
import com.yanlisdefteri.app.ui.navigation.PaperSettingsRoute
import com.yanlisdefteri.app.ui.navigation.popIfCurrent

/** A4 hazırlama, kâğıt ayarları ve önizleme ekranlarını kaydeder. */
fun NavGraphBuilder.paperGraph(
    navController: NavController,
    dependencies: PaperDependencies,
    onAddQuestions: () -> Unit,
    onPrint: (PaperPdf) -> Unit,
) {
    composable<A4Route> { entry ->
        val route = entry.toRoute<A4Route>()
        A4Destination(
            dependencies = dependencies,
            routeIds = route.questionIds,
            arrivalId = route.arrivalId,
            onAddQuestions = onAddQuestions,
            onOpenSettings = { navController.navigate(PaperSettingsRoute) { launchSingleTop = true } },
            onOpenPreview = { navController.navigate(PaperPreviewRoute()) { launchSingleTop = true } },
        )
    }
    composable<PaperSettingsRoute> { entry ->
        // Hızlı çift dokunuşta ikinci kez geri gidilmez.
        PaperSettingsDestination(dependencies, onBack = { navController.popIfCurrent(entry.id) })
    }
    composable<PaperPreviewRoute> { entry ->
        PreviewDestination(
            dependencies = dependencies,
            fixedIds = entry.toRoute<PaperPreviewRoute>().questionIds,
            onBack = { navController.popIfCurrent(entry.id) },
            onPrint = onPrint,
        )
    }
}
