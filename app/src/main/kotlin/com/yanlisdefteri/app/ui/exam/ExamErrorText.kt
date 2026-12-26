package com.yanlisdefteri.app.ui.exam

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
internal fun ExamErrorText(text: String) {
    Text(
        text = text,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = AppTheme.typography.bodyMedium,
        color = AppTheme.colors.danger,
    )
}
