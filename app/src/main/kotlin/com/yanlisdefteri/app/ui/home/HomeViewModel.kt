package com.yanlisdefteri.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

private const val STOP_TIMEOUT_MS = 5_000L

sealed interface HomeUiState {
    data object Loading : HomeUiState

    data class Ready(
        val summary: HomeSummary,
    ) : HomeUiState

    data object Error : HomeUiState
}

class HomeViewModel(
    private val source: HomeSource,
) : ViewModel() {
    private val attempt = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<HomeUiState> =
        attempt
            .flatMapLatest {
                source.summary
                    .map<HomeSummary, HomeUiState> { HomeUiState.Ready(it) }
                    .onStart { emit(HomeUiState.Loading) }
                    // Hata ekranda gösterilir; akış yalnız yeniden denemeyle tekrar kurulur.
                    .catch { emit(HomeUiState.Error) }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeUiState.Loading)

    fun retry() {
        attempt.update { it + 1 }
    }
}
