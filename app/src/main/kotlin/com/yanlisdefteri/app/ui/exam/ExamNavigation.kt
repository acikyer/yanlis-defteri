package com.yanlisdefteri.app.ui.exam

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.yanlisdefteri.app.exam.ExamSource
import com.yanlisdefteri.app.ui.navigation.ExamRoute
import com.yanlisdefteri.app.ui.navigation.ExamSetupRoute
import com.yanlisdefteri.app.ui.navigation.HomeRoute
import com.yanlisdefteri.app.ui.navigation.TopicsRoute
import com.yanlisdefteri.app.ui.navigation.openTab
import java.time.Clock

/** [onClose] kurma ekranından çıkar; [onSaved] çağrıldığında deneme hedefleri yığından kalkmıştır. */
@Suppress("LongParameterList")
fun NavGraphBuilder.examGraph(
    navController: NavController,
    source: ExamSource,
    clock: Clock,
    onClose: () -> Unit,
    onSaved: () -> Unit,
) {
    composable<ExamSetupRoute> {
        ExamSetupDestination(
            source = source,
            onClose = onClose,
            onOpenExam = { navController.navigate(ExamRoute) { launchSingleTop = true } },
        )
    }
    composable<ExamRoute> {
        ExamDestination(
            source = source,
            clock = clock,
            onBackToSetup = { navController.popBackStack<ExamRoute>(inclusive = true) },
            onLeave = {
                navController.popBackStack<ExamRoute>(inclusive = true)
                onClose()
            },
            onSaved = {
                navController.popBackStack<ExamSetupRoute>(inclusive = true)
                onSaved()
            },
        )
    }
}

/** Uygulamadaki bağlama: çıkış ana ekrana, kayıt sonrası konu haritasına. */
fun NavGraphBuilder.appExamGraph(
    navController: NavController,
    source: ExamSource,
    clock: Clock,
) = examGraph(
    navController = navController,
    source = source,
    clock = clock,
    onClose = { navController.popBackStack<HomeRoute>(inclusive = false) },
    onSaved = { navController.openTab(TopicsRoute) },
)
