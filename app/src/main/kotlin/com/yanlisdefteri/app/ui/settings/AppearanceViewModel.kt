package com.yanlisdefteri.app.ui.settings

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.settings.ThemeMode
import com.yanlisdefteri.app.settings.ThemePreference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException

private const val TAG = "Appearance"
private const val STOP_TIMEOUT_MILLIS = 5_000L

class AppearanceViewModel(
    private val preference: ThemePreference,
    private val saveScope: CoroutineScope,
) : ViewModel() {
    val mode: StateFlow<ThemeMode> =
        preference.mode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ThemeMode.SYSTEM)

    private val mutableSaveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = mutableSaveFailed.asStateFlow()

    fun select(mode: ThemeMode) {
        saveScope.launch {
            try {
                preference.setMode(mode)
                mutableSaveFailed.value = false
            } catch (error: IOException) {
                Log.w(TAG, "Tema tercihi yazılamadı", error)
                mutableSaveFailed.value = true
            }
        }
    }
}
