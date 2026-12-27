package com.yanlisdefteri.app.widget

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute
import com.yanlisdefteri.app.ui.navigation.CameraRoute
import com.yanlisdefteri.app.ui.navigation.HomeRoute
import com.yanlisdefteri.app.ui.navigation.holdsUnsavedPhotos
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
    if (isPlainCameraOnTop()) return
    // Açık çekim oturumu yeniden kurulursa kareler, üstündeki seçim kapatılırsa seçilenler kaybolur.
    if (topmostCamera() == CameraRoute() && !holdsUnsavedPhotos()) {
        popBackStack<CameraRoute>(inclusive = false)
    } else {
        // launchSingleTop en üstteki özel kipli kameranın yerine geçerdi.
        navigate(CameraRoute())
    }
}

private fun NavController.isPlainCameraOnTop(): Boolean {
    val top = currentBackStackEntry ?: return false
    return top.destination.hasRoute<CameraRoute>() && top.toRoute<CameraRoute>() == CameraRoute()
}

private fun NavController.topmostCamera(): CameraRoute? =
    try {
        getBackStackEntry<CameraRoute>().toRoute<CameraRoute>()
    } catch (_: IllegalArgumentException) {
        null
    }
