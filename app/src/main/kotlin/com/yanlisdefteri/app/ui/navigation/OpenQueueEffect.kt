package com.yanlisdefteri.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavController

/** Süren işlem bildirimine dokunuş; grafik kurulduktan sonra çağrılır. */
@Composable
fun OpenQueueEffect(
    navController: NavController,
    requested: Boolean,
    onOpened: () -> Unit,
) {
    LaunchedEffect(requested) {
        if (requested) {
            navController.openScreen(QueueRoute)
            onOpened()
        }
    }
}
