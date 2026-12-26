package com.yanlisdefteri.app.ui.topics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

sealed interface TopicsUiState {
    data object Loading : TopicsUiState

    data class Content(
        val topics: List<TopicSummary>,
        val ranking: List<TopicSummary>,
        val books: List<BookSummary>,
        val unassigned: Map<Subject?, Int>,
    ) : TopicsUiState
}

class TopicsViewModel(
    source: MistakeSource,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    val state: StateFlow<TopicsUiState> =
        source.records
            .map<List<MistakeRecord>, TopicsUiState> { records ->
                TopicsUiState.Content(
                    topics = topicSummaries(source.topics, records),
                    ranking = rankedTopics(source.topics, records),
                    books = bookSummaries(records),
                    unassigned = unassignedPending(source.topics, records),
                )
            }.flowOn(dispatcher)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), TopicsUiState.Loading)
}
