package com.yanlisdefteri.app.ui.navigation

import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute

fun NavController.openBackupPicker() {
    openScreen(SettingsRoute)
    currentBackStackEntry
        ?.takeIf { it.destination.hasRoute<SettingsRoute>() }
        ?.savedStateHandle
        ?.set(PICK_BACKUP_KEY, true)
}
