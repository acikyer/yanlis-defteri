package com.yanlisdefteri.app.ui.navigation

import androidx.navigation.NavController

/** Ekran yığının tepesinde değilse dokunuş ikinci kez gelmiştir. */
internal fun NavController.isCurrent(entryId: String): Boolean = currentBackStackEntry?.id == entryId

internal fun NavController.popIfCurrent(entryId: String) {
    if (isCurrent(entryId)) popBackStack()
}
