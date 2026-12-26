package com.yanlisdefteri.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.BottomNavBar
import com.yanlisdefteri.app.ui.components.BottomNavItem
import com.yanlisdefteri.app.ui.icons.AppIcons

private enum class Tab { HOME, NOTEBOOK, TOPICS, A4 }

/** Yalnız sekme ekranlarında görünür. */
@Composable
internal fun AppBottomBar(navController: NavHostController) {
    val entry by navController.currentBackStackEntryAsState()
    // İlk karede yığın henüz boştur; başlangıç ekranı sayılır.
    val selected = entry?.let { tabOf(it.destination) ?: return } ?: Tab.HOME
    BottomNavBar(
        items =
            listOf(
                BottomNavItem(Tab.HOME, stringResource(R.string.nav_home), AppIcons.Home),
                BottomNavItem(Tab.NOTEBOOK, stringResource(R.string.nav_notebook), AppIcons.Book),
                BottomNavItem(Tab.TOPICS, stringResource(R.string.nav_topics), AppIcons.Topics),
                BottomNavItem(Tab.A4, stringResource(R.string.nav_a4), AppIcons.Page),
            ),
        selected = selected,
        onSelect = { navController.openTab(it.route()) },
        onAdd = { navController.openScreen(GalleryRoute) },
    )
}

private fun tabOf(destination: NavDestination): Tab? =
    when {
        destination.hasRoute<HomeRoute>() -> Tab.HOME
        destination.hasRoute<NotebookRoute>() -> Tab.NOTEBOOK
        destination.hasRoute<TopicsRoute>() -> Tab.TOPICS
        destination.hasRoute<A4Route>() -> Tab.A4
        else -> null
    }

private fun Tab.route(): Any =
    when (this) {
        Tab.HOME -> HomeRoute
        Tab.NOTEBOOK -> NotebookRoute()
        Tab.TOPICS -> TopicsRoute
        Tab.A4 -> A4Route()
    }
