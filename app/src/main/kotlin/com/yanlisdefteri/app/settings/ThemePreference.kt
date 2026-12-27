package com.yanlisdefteri.app.settings

import com.yanlisdefteri.data.settings.ThemeMode
import kotlinx.coroutines.flow.Flow

interface ThemePreference {
    val mode: Flow<ThemeMode>

    /** Yazılamazsa IOException fırlatır. */
    suspend fun setMode(mode: ThemeMode)
}
