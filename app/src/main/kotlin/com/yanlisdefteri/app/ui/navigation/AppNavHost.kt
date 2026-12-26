package com.yanlisdefteri.app.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.yanlisdefteri.app.ui.home.HomeSource
import com.yanlisdefteri.app.ui.home.homeGraph
import com.yanlisdefteri.app.ui.theme.AppTheme

/** `destinations` ana ekran dışındaki ekranların kayıtlarını ekler. */
@Composable
fun AppNavHost(
    homeSource: HomeSource,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    destinations: NavGraphBuilder.(NavHostController) -> Unit = {},
) {
    // Üst boşluğu ekran başlıkları kendi zeminiyle doldurur.
    val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    Column(modifier.fillMaxSize().background(AppTheme.colors.background).windowInsetsPadding(insets)) {
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            homeGraph(navController, homeSource)
            destinations(navController)
        }
        AppBottomBar(navController)
    }
}
