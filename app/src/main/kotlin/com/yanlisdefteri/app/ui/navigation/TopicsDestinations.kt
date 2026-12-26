package com.yanlisdefteri.app.ui.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController

/** Konular ekranlarını uygulamanın gezinmesine bağlar. */
fun NavGraphBuilder.topicsDestinations(
    navController: NavHostController,
    sources: TopicsSources,
) {
    topicsGraph(
        sources = sources,
        onOpenTopic = { navController.openScreen(NotebookRoute(topicId = it)) },
        onOpenBook = { book, test -> navController.openScreen(NotebookRoute(bookName = book, testName = test)) },
        onOpenRanking = { navController.openScreen(TopicRankingRoute) },
        onBack = { navController.popBackStack<TopicRankingRoute>(inclusive = true) },
    )
}
