package com.yanlisdefteri.app.settings

import kotlinx.coroutines.flow.Flow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

interface ThemePreference {
    val mode: Flow<ThemeMode>

    /** Yazılamazsa IOException fırlatır. */
    suspend fun setMode(mode: ThemeMode)
}
