package com.yanlisdefteri.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.yanlisdefteri.app.ui.topics.TopicRankingScreen
import com.yanlisdefteri.app.ui.topics.TopicsScreen
import com.yanlisdefteri.app.ui.topics.TopicsUiState
import com.yanlisdefteri.app.ui.topics.TopicsViewModel
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.core.model.NotebookEntry
import kotlinx.coroutines.flow.Flow

fun NavGraphBuilder.topicsGraph(
    entries: Flow<List<NotebookEntry>>,
    onOpenTopic: (String) -> Unit,
    onOpenBook: (bookName: String, testName: String?) -> Unit,
    onOpenRanking: () -> Unit,
    onBack: () -> Unit,
) {
    composable<TopicsRoute> {
        TopicsScreen(topicsState(entries), onOpenTopic, onOpenBook, onOpenRanking)
    }
    composable<TopicRankingRoute> {
        TopicRankingScreen(topicsState(entries), onOpenTopic, onBack)
    }
}

@Composable
private fun topicsState(entries: Flow<List<NotebookEntry>>): TopicsUiState {
    val viewModel = viewModel { TopicsViewModel(CurriculumParser::bundled, entries) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    return state
}
