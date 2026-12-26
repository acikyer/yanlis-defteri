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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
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
    loadCurriculum: () -> Curriculum,
    entries: Flow<List<NotebookEntry>>,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val curriculum by lazy(loadCurriculum)

    val state: StateFlow<TopicsUiState> =
        entries
            .map<List<NotebookEntry>, TopicsUiState> { topicsContent(curriculum, it) }
            .flowOn(dispatcher)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), TopicsUiState.Loading)
}
