package com.yanlisdefteri.app.ui.topics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.ui.theme.AppTheme

/** Yalnız süs: sayı satırda yazıyla da verilir. */
@Composable
internal fun TopicBar(
    fraction: Float,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(4.dp)
    Box(modifier.height(12.dp).background(colors.tint, shape)) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(if (highlighted) colors.dangerFill else colors.brand, shape),
        )
    }
}
