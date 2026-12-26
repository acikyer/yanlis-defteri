package com.yanlisdefteri.app.ui.paper

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.theme.AppTheme

/** Bu ölçeğin üstünde yan yana duran öğeler alt satıra iner. */
internal const val LARGE_FONT = 1.3f

@Composable
internal fun tonalTextButtonColors(): ButtonColors =
    ButtonDefaults.textButtonColors(containerColor = AppTheme.colors.tint, contentColor = AppTheme.colors.onTint)

/** Sonradan beliren durum ve hata yazısı; ekran okuyucu kendiliğinden okur. */
@Composable
internal fun Notice(
    text: String,
    modifier: Modifier = Modifier,
    error: Boolean = false,
) {
    Text(
        text = text,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = AppTheme.typography.bodyMedium,
        color = if (error) AppTheme.colors.danger else AppTheme.colors.muted,
    )
}

@Composable
internal fun ReadFailure(
    message: String,
    onRetry: () -> Unit,
) {
    Notice(message, Modifier.padding(vertical = 8.dp), error = true)
    AppButton(stringResource(R.string.paper_retry), onRetry, Modifier.fillMaxWidth(), ButtonKind.TONAL)
}
