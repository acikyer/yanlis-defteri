package com.yanlisdefteri.app.ui.tagging

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.theme.AppTheme

/** Başlık, serbest içerik ve "Vazgeç" düğmesi. */
@Composable
internal fun TaggingDialog(
    title: String,
    onDismiss: () -> Unit,
    dismissEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = { if (dismissEnabled) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        // Genişlik belli olmalı: içeriğe göre ölçülen pencerede yazı alanı yerleşimi oturmuyor.
        Surface(
            modifier = Modifier.padding(horizontal = 28.dp).widthIn(max = 360.dp).fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = AppTheme.colors.surface,
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = title,
                    style = AppTheme.typography.titleLarge,
                    color = AppTheme.colors.ink,
                    modifier = Modifier.semantics { heading() },
                )
                content()
                AppButton(
                    text = stringResource(R.string.tagging_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    kind = ButtonKind.TONAL,
                    enabled = dismissEnabled,
                )
            }
        }
    }
}
