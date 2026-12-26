package com.yanlisdefteri.app.ui.exam

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.yanlisdefteri.app.exam.ExamGateway
import com.yanlisdefteri.app.exam.ExamStore
import com.yanlisdefteri.app.ui.navigation.ExamSetupRoute
import kotlinx.serialization.Serializable
import java.time.Clock

/** Çözme ve işaretleme aynı hedeftir; hangisinin görüneceğini yarım kayıttaki aşama belirler. */
@Serializable
data object ExamRoute

/** [onClose] kurma ekranından çıkar; [onSaved] çağrıldığında deneme hedefleri yığından kalkmıştır. */
@Suppress("LongParameterList")
fun NavGraphBuilder.examGraph(
    navController: NavController,
    gateway: ExamGateway,
    store: ExamStore,
    clock: Clock,
    onClose: () -> Unit,
    onSaved: () -> Unit,
) {
    composable<ExamSetupRoute> {
        ExamSetupDestination(
            gateway = gateway,
            store = store,
            clock = clock,
            onClose = onClose,
            onOpenExam = { navController.navigate(ExamRoute) { launchSingleTop = true } },
        )
    }
    composable<ExamRoute> {
        ExamDestination(
            gateway = gateway,
            store = store,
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
