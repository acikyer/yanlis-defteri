package com.yanlisdefteri.app.ui.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import com.yanlisdefteri.app.paper.PaperPdf
import com.yanlisdefteri.app.scan.ScannedQuestions
import com.yanlisdefteri.app.ui.paper.PaperDependencies
import com.yanlisdefteri.app.ui.paper.paperGraph
import com.yanlisdefteri.app.ui.scan.scanGraph

/** Kâğıda basma ve basılı kâğıttan geri okuma ekranları. */
fun NavGraphBuilder.outputGraph(
    navController: NavController,
    paper: PaperDependencies,
    scannedQuestions: ScannedQuestions,
    onPrint: (PaperPdf) -> Unit,
) {
    paperGraph(
        navController = navController,
        dependencies = paper,
        onAddQuestions = { navController.openTab(NotebookRoute()) },
        onPrint = onPrint,
    )
    scanGraph(
        navController = navController,
        questions = scannedQuestions,
        onClose = { navController.popBackStack() },
        onOpenQuestion = { navController.openScreen(QuestionInfoRoute(it)) },
    )
}
