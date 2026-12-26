package com.yanlisdefteri.app

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import com.yanlisdefteri.app.ui.navigation.PaperSettingsRoute
import com.yanlisdefteri.app.ui.navigation.ReviewSettingsRoute
import com.yanlisdefteri.app.ui.navigation.TopicsRoute
import com.yanlisdefteri.app.ui.navigation.openScreen
import com.yanlisdefteri.app.ui.navigation.openTab
import com.yanlisdefteri.app.ui.report.ReportsRoute
import com.yanlisdefteri.app.ui.report.reportGraph
import com.yanlisdefteri.app.ui.settings.SettingsLinks
import com.yanlisdefteri.app.ui.settings.SettingsSummarySources
import com.yanlisdefteri.app.ui.settings.settingsScreen
import com.yanlisdefteri.app.ui.settings.settingsSubtitles
import java.time.LocalDate

/** Ayarlar ve haftalık karne ekranları. */
fun NavGraphBuilder.settingsDestinations(
    navController: NavHostController,
    application: YanlisDefteriApplication,
) {
    val container = application.container
    val summaries =
        SettingsSummarySources(
            paper = container.paper.settingsStore.settings,
            review = application.reviewSettingsGateway.settings,
            reports = container.reportDependencies.source,
            today = { LocalDate.now(container.clock) },
        )
    val links =
        SettingsLinks(
            onBack = { navController.popBackStack() },
            onOpenLayout = { navController.openScreen(PaperSettingsRoute) },
            onOpenGoal = { navController.openScreen(ReviewSettingsRoute) },
            onOpenReports = { navController.openScreen(ReportsRoute) },
        )
    settingsScreen(container.settingsDependencies, links) { settingsSubtitles(summaries) }
    reportGraph(
        container.reportDependencies,
        onBack = { navController.popBackStack() },
        onOpenReport = { navController.openScreen(it) },
        // Konu haritasında tek konu seçen rota yok.
        onTopicClick = { navController.openTab(TopicsRoute) },
    )
}
