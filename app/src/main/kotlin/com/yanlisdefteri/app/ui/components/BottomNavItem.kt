package com.yanlisdefteri.app.ui.components

import androidx.compose.ui.graphics.vector.ImageVector

data class BottomNavItem<T>(
    val key: T,
    val label: String,
    val icon: ImageVector,
)
