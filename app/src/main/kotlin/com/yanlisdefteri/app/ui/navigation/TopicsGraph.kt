package com.yanlisdefteri.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.yanlisdefteri.app.ui.topics.TopicRankingScreen
import com.yanlisdefteri.app.ui.topics.TopicsScreen
import com.yanlisdefteri.app.ui.topics.TopicsViewModel

fun NavGraphBuilder.topicsGraph(
    sources: TopicsSources,
    onOpenTopic: (String) -> Unit,
    onOpenBook: (bookName: String, testName: String?) -> Unit,
    onOpenRanking: () -> Unit,
    onBack: () -> Unit,
) {
    composable<TopicsRoute> {
        val model = topicsViewModel(sources)
        val state by model.state.collectAsStateWithLifecycle()
        TopicsScreen(state, onOpenTopic, onOpenBook, onOpenRanking, model::retry)
    }
    composable<TopicRankingRoute> {
        val model = topicsViewModel(sources)
        val state by model.state.collectAsStateWithLifecycle()
        TopicRankingScreen(state, onOpenTopic, onBack, model::retry)
    }
}

@Composable
private fun topicsViewModel(sources: TopicsSources): TopicsViewModel =
    viewModel { TopicsViewModel(sources.curriculum, sources.entries) }
