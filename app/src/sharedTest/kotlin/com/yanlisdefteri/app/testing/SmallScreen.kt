package com.yanlisdefteri.app.testing

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme

/** 360x640 dp ekran ve 1.5x yazı ölçeği. */
@Composable
fun SmallScreenLargeFont(content: @Composable () -> Unit) {
    val density = LocalDensity.current.density
    CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 1.5f)) {
        YanlisDefteriTheme { Box(Modifier.requiredSize(360.dp, 640.dp)) { content() } }
    }
}
