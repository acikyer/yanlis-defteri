package com.yanlisdefteri.app.ui.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.toRoute

/** Sonuçlar, düzeltme, kırpma ve soru bilgisi ekranlarını birbirine bağlar. */
fun NavGraphBuilder.correctionGraph(
    navController: NavController,
    dependencies: CorrectionDependencies,
) {
    editGraph(
        navController = navController,
        gateway = dependencies.edit,
        onEdited = navController::showQuestion,
        onSplit = navController::showResults,
    )
    resultsGraph(
        navController = navController,
        gateway = dependencies.results,
        onEdit = { navController.openScreen(EditRoute(it)) },
        onRetake = { navController.openScreen(CameraRoute(retakePhotoId = it)) },
        onSplit = { navController.openScreen(CropRoute(it)) },
        onSaved = navController::showNotebook,
    )
    taggingGraph(
        navController = navController,
        gateway = dependencies.tagging,
        onShare = dependencies.sharer::share,
        onTakeSolutionPhoto = { navController.openScreen(CameraRoute(singleShot = true)) },
        onEditImage = { navController.openScreen(EditRoute(it)) },
    )
}

private fun NavController.showQuestion(questionId: String) {
    val opened =
        try {
            getBackStackEntry<QuestionInfoRoute>().toRoute<QuestionInfoRoute>().questionId == questionId
        } catch (_: IllegalArgumentException) {
            false
        }
    if (opened) {
        popBackStack<QuestionInfoRoute>(inclusive = false)
    } else {
        navigate(QuestionInfoRoute(questionId)) { popUpTo<EditRoute> { inclusive = true } }
    }
}

private fun NavController.showResults() {
    if (!popBackStack<ResultsRoute>(inclusive = false)) {
        navigate(ResultsRoute) { popUpTo<EditRoute> { inclusive = true } }
    }
}

private fun NavController.showNotebook() {
    // Önce atılır ki sekme durumuyla birlikte saklanıp geri gelmesin.
    popBackStack<ResultsRoute>(inclusive = true)
    openTab(NotebookRoute())
    // Defterin eski yığını geri geldiyse listenin kendisi gösterilir.
    popBackStack<NotebookRoute>(inclusive = false)
}
