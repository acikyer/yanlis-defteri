package com.yanlisdefteri.app.ui.navigation

import android.util.Log
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute

/** Çift dokunuş aynı ekranı üst üste açmaz. */
fun NavController.openScreen(route: Any) {
    // Henüz eklenmemiş ekrana gitmek uygulamayı düşürür.
    if (graph.none { it.hasRoute(route::class) }) {
        Log.w("Navigation", "Ekran kayıtlı değil: ${route::class.simpleName}")
        return
    }
    navigate(route) { launchSingleTop = true }
}

/** Sekmeler birbirinin üstüne yığılmaz; her sekme kendi durumunu saklar. */
fun NavController.openTab(route: Any) {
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
        destination.hasRoute<A4Route>() -> toRoute<A4Route>() == A4Route()
        else -> false
    }
