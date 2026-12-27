package com.yanlisdefteri.app.ui.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.ui.Loaded
import com.yanlisdefteri.app.ui.RetryableFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException

private const val STOP_TIMEOUT_MS = 5_000L

sealed interface HomeUiState {
    data object Loading : HomeUiState

    data class Ready(
        val summary: HomeSummary,
        val dismissFailed: Boolean = false,
    ) : HomeUiState

    data object Error : HomeUiState
}

class HomeViewModel(
    private val source: HomeSource,
) : ViewModel() {
    private val summary = RetryableFlow(source.summary)

    private val dismissFailed = MutableStateFlow(false)

    val state: StateFlow<HomeUiState> =
        summary.flow
            .combine(dismissFailed) { loaded, failed ->
                when (loaded) {
                    Loaded.Pending -> HomeUiState.Loading
                    Loaded.Failed -> HomeUiState.Error
                    is Loaded.Value -> HomeUiState.Ready(loaded.value, failed)
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeUiState.Loading)

    fun retry() = summary.retry()

    fun dismissCorruptDatabase(seenCopy: String) {
        viewModelScope.launch {
            dismissFailed.value = false
            try {
                source.dismissCorruptDatabase(seenCopy)
            } catch (error: IOException) {
                Log.w("Home", "Bozuk defter kopyası silinemedi", error)
                dismissFailed.value = true
            }
        }
    }
}
