package com.yanlisdefteri.app.ui.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.app.ui.theme.LightAppColors

/** Kamera ekranının başlığı iki temada da koyudur. */
@Composable
internal fun ScanHeader(
    torchOn: Boolean?,
    onClose: () -> Unit,
    onToggleTorch: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(LightAppColors.ink)
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 12.dp)
                .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconButton(AppIcons.Close, stringResource(R.string.scan_close), onClose, tint = LightAppColors.onInverse)
        Text(
            text = stringResource(R.string.scan_title),
            style = AppTheme.typography.titleLarge,
            color = LightAppColors.onInverse,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (torchOn == null) {
            Spacer(Modifier.size(48.dp))
        } else {
            TorchToggle(torchOn, onToggleTorch)
        }
    }
}

@Composable
private fun TorchToggle(
    on: Boolean,
    onToggle: () -> Unit,
) {
    val label = stringResource(R.string.scan_torch)
    val value = stringResource(if (on) R.string.scan_torch_on else R.string.scan_torch_off)
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (on) LightAppColors.highlight else LightAppColors.ink)
                .toggleable(value = on, role = Role.Switch, onValueChange = { onToggle() })
                .semantics {
                    contentDescription = label
                    stateDescription = value
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            AppIcons.Flash,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = if (on) LightAppColors.onHighlight else LightAppColors.onInverse,
        )
    }
}
