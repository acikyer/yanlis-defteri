package com.yanlisdefteri.app.ui.navigation

import androidx.navigation.NavController

/** Çift dokunuş aynı ekranı üst üste açmaz. */
fun NavController.openScreen(route: Any) {
    navigate(route) { launchSingleTop = true }
}

/** Sekmeler birbirinin üstüne yığılmaz; her sekme kendi durumunu saklar. */
fun NavController.openTab(route: Any) {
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
