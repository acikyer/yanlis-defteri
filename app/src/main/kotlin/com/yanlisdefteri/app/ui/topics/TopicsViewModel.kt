package com.yanlisdefteri.app.ui.topics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

sealed interface TopicsUiState {
    data object Loading : TopicsUiState

    data class Content(
        val topics: List<MapTopic>,
        val ranking: List<MapTopic>,
        val books: List<BookSummary>,
        val unassigned: Map<Subject?, Int>,
    ) : TopicsUiState
}

class TopicsViewModel(
    curriculum: Flow<Curriculum>,
    entries: Flow<List<NotebookEntry>>,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    val state: StateFlow<TopicsUiState> =
        combine<Curriculum, List<NotebookEntry>, TopicsUiState>(curriculum, entries, ::topicsContent)
            .flowOn(dispatcher)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), TopicsUiState.Loading)
}
