package com.yanlisdefteri.app.ui.results

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/** 360 dp genişlik ve 1.5 yazı ölçeği. */
@Composable
fun NarrowLargeFont(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) {
        Box(Modifier.width(360.dp).fillMaxHeight()) { content() }
    }
}
