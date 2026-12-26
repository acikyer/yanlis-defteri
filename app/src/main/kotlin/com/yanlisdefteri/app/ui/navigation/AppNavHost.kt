package com.yanlisdefteri.app.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.yanlisdefteri.app.ui.home.HomeScreen
import com.yanlisdefteri.app.ui.report.ReportDependencies
import com.yanlisdefteri.app.ui.report.reportGraph
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
fun AppNavHost(
    reports: ReportDependencies,
    modifier: Modifier = Modifier,
    onTopicClick: (String) -> Unit = {},
    navController: NavHostController = rememberNavController(),
) {
    // Üst boşluğu ekran başlıkları kendi zeminiyle doldurur.
    val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    Box(modifier.fillMaxSize().background(AppTheme.colors.background).windowInsetsPadding(insets)) {
        NavHost(navController = navController, startDestination = HomeRoute) {
            composable<HomeRoute> { HomeScreen() }
            reportGraph(
                reports,
                onBack = { navController.popBackStack() },
                onOpenReport = { navController.navigate(it) },
                onTopicClick = onTopicClick,
            )
        }
    }
}
