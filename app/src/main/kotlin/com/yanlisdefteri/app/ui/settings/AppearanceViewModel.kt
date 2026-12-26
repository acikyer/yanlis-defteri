package com.yanlisdefteri.app.ui.settings

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.settings.ThemePreference
import com.yanlisdefteri.data.settings.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import java.io.IOException

private const val TAG = "Appearance"
private const val STOP_TIMEOUT_MILLIS = 5_000L

class AppearanceViewModel(
    private val preference: ThemePreference,
    private val writes: WriteQueue,
) : ViewModel() {
    /** Tercih okunana kadar null. */
    val mode: StateFlow<ThemeMode?> =
        preference.mode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    private val mutableSaveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = mutableSaveFailed.asStateFlow()

    fun select(mode: ThemeMode) {
        writes.submit {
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
