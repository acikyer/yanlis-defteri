package com.yanlisdefteri.app.widget

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavController
import androidx.navigation.toRoute
import com.yanlisdefteri.app.ui.navigation.CameraRoute
import com.yanlisdefteri.app.ui.navigation.HomeRoute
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
        } else {
            navController.showPlainCamera()
        }
        onOpened()
    }
}

private fun NavController.showPlainCamera() {
    // Açık çekim oturumu yeniden kurulursa çekilen kareler kaybolur.
    if (topmostCamera() == CameraRoute()) {
        popBackStack<CameraRoute>(inclusive = false)
    } else {
        // launchSingleTop en üstteki özel kipli kameranın yerine geçerdi.
        navigate(CameraRoute())
    }
}

private fun NavController.topmostCamera(): CameraRoute? =
    try {
        getBackStackEntry<CameraRoute>().toRoute<CameraRoute>()
    } catch (_: IllegalArgumentException) {
        null
    }
