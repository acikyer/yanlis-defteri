package com.yanlisdefteri.app.widget

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavController
import com.yanlisdefteri.app.ui.navigation.CameraRoute
import com.yanlisdefteri.app.ui.navigation.HomeRoute
import com.yanlisdefteri.app.ui.navigation.openScreen
import com.yanlisdefteri.app.ui.navigation.openTab

@Composable
fun OpenCameraEffect(
    navController: NavController,
    requested: Boolean,
    onOpened: () -> Unit,
) {
    LaunchedEffect(requested) {
        if (!requested) return@LaunchedEffect
        // Kamera ekranı kayıtlı değilken gezinmek uygulamayı çökertir.
        if (navController.graph.findNode<CameraRoute>() == null) {
            navController.openTab(HomeRoute)
        } else if (!navController.popBackStack<CameraRoute>(inclusive = false)) {
            // Açık çekim oturumu yeniden kurulursa çekilen kareler kaybolur.
            navController.openScreen(CameraRoute())
        }
        onOpened()
    }
}
