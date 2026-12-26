package com.yanlisdefteri.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.yanlisdefteri.app.ui.topics.MistakeSource
import com.yanlisdefteri.app.ui.topics.TopicRankingScreen
import com.yanlisdefteri.app.ui.topics.TopicsScreen
import com.yanlisdefteri.app.ui.topics.TopicsUiState
import com.yanlisdefteri.app.ui.topics.TopicsViewModel

fun NavGraphBuilder.topicsGraph(
    source: MistakeSource,
    onOpenTopic: (String) -> Unit,
    onOpenBook: (bookName: String, testName: String?) -> Unit,
    onOpenRanking: () -> Unit,
    onBack: () -> Unit,
) {
    composable<TopicsRoute> {
        TopicsScreen(topicsState(source), onOpenTopic, onOpenBook, onOpenRanking)
    }
    composable<TopicRankingRoute> {
        TopicRankingScreen(topicsState(source), onOpenTopic, onBack)
    }
}

@Composable
private fun topicsState(source: MistakeSource): TopicsUiState {
    val viewModel = viewModel { TopicsViewModel(source) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    return state
}
