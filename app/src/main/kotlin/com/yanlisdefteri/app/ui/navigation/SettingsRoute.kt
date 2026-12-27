package com.yanlisdefteri.app.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object SettingsRoute

/** Ayarlar açılınca yedek seçiciyi bir kez açtıran istek. */
const val PICK_BACKUP_KEY = "pickBackup"
