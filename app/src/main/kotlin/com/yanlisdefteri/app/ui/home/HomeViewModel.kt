package com.yanlisdefteri.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.ui.Loaded
import com.yanlisdefteri.app.ui.RetryableFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MS = 5_000L

sealed interface HomeUiState {
    data object Loading : HomeUiState

    data class Ready(
        val summary: HomeSummary,
    ) : HomeUiState

    data object Error : HomeUiState
}

class HomeViewModel(
    source: HomeSource,
) : ViewModel() {
    private val summary = RetryableFlow(source.summary)

    val state: StateFlow<HomeUiState> =
        summary.flow
            .map { loaded ->
                when (loaded) {
                    Loaded.Pending -> HomeUiState.Loading
                    Loaded.Failed -> HomeUiState.Error
                    is Loaded.Value -> HomeUiState.Ready(loaded.value)
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeUiState.Loading)

    fun retry() = summary.retry()
}
