package com.yanlisdefteri.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
fun ProgressBar(
    /** null: süre bilinmiyor, hareketli çubuk. */
    progress: Float?,
    modifier: Modifier = Modifier,
    label: String? = null,
    trackColor: Color = AppTheme.colors.tint,
    fillColor: Color = AppTheme.colors.accent,
) {
    if (progress == null) {
        LinearProgressIndicator(
            modifier
                .fillMaxWidth()
                .height(6.dp)
                .semantics { if (label != null) contentDescription = label },
            color = AppTheme.colors.accent,
            trackColor = AppTheme.colors.tint,
        )
        return
    }
    val fraction = if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f)
    val shape = RoundedCornerShape(3.dp)
    Box(
        modifier
            .fillMaxWidth()
            .height(6.dp)
            .background(trackColor, shape)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                if (label != null) contentDescription = label
            },
    ) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(fillColor, shape))
    }
}
