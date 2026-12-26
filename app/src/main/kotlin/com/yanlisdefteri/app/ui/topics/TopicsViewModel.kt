package com.yanlisdefteri.app.ui.topics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.ui.Loaded
import com.yanlisdefteri.app.ui.RetryableFlow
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

sealed interface TopicsUiState {
    data object Loading : TopicsUiState

    data object Failed : TopicsUiState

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
    private val content = RetryableFlow(combine(curriculum, entries, ::topicsContent).flowOn(dispatcher))

    val state: StateFlow<TopicsUiState> =
        content.flow
            .map { loaded ->
                when (loaded) {
                    Loaded.Pending -> TopicsUiState.Loading
                    Loaded.Failed -> TopicsUiState.Failed
                    is Loaded.Value -> loaded.value
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), TopicsUiState.Loading)

    fun retry() = content.retry()
}
