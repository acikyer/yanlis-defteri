package com.yanlisdefteri.app.ui.navigation

import android.util.Log
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute

/** Çift dokunuş aynı ekranı üst üste açmaz. */
fun NavController.openScreen(route: Any) {
    if (!isRegistered(route)) return
    navigate(route) { launchSingleTop = true }
}

/** Sekmeler birbirinin üstüne yığılmaz; her sekme kendi durumunu saklar. */
fun NavController.openTab(route: Any) {
    if (!isRegistered(route)) return
    popToTabRoot()
    // Başlangıç sekmesine navigate ile dönülürse saklanan yığın geri gelebilir.
    if (route == HomeRoute) {
        popBackStack<HomeRoute>(inclusive = false, saveState = true)
        return
    }
    navigate(route) {
        popUpTo<HomeRoute> { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

// Henüz eklenmemiş ekrana gitmek uygulamayı düşürür.
private fun NavController.isRegistered(route: Any): Boolean {
    val registered = graph.any { it.hasRoute(route::class) }
    if (!registered) Log.w("Navigation", "Ekran kayıtlı değil: ${route::class.simpleName}")
    return registered
}

// Parametreli ekran sekme durumu olarak saklanırsa sekme sonradan süzgeçli ya da eski seçimle açılır.
private fun NavController.popToTabRoot() {
    while (currentBackStackEntry?.isTabRoot() == false) {
        if (!popBackStack()) return
    }
}

private fun NavBackStackEntry.isTabRoot(): Boolean =
    when {
        destination.hasRoute<HomeRoute>() || destination.hasRoute<TopicsRoute>() -> true
        destination.hasRoute<NotebookRoute>() -> toRoute<NotebookRoute>() == NotebookRoute()
        destination.hasRoute<A4Route>() -> toRoute<A4Route>().questionIds.isEmpty()
        else -> false
    }
