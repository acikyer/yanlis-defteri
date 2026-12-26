package com.yanlisdefteri.app.ui.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
internal fun PermissionPanel(
    permanentlyDenied: Boolean,
    actions: GalleryActions,
) {
    val message = if (permanentlyDenied) R.string.gallery_permission_denied else R.string.gallery_permission_message
    EmptyState(
        icon = AppIcons.Picture,
        title = stringResource(R.string.gallery_permission_title),
        message = stringResource(message),
        modifier = Modifier.padding(vertical = 32.dp),
    ) {
        if (permanentlyDenied) {
            AppButton(stringResource(R.string.gallery_open_settings), actions.onOpenSettings, Modifier.fillMaxWidth())
        } else {
            AppButton(stringResource(R.string.gallery_grant), actions.onRequestPermission, Modifier.fillMaxWidth())
        }
        AppButton(
            text = stringResource(R.string.gallery_pick_system),
            onClick = actions.onPickFromSystem,
            modifier = Modifier.fillMaxWidth(),
            kind = ButtonKind.OUTLINED,
        )
    }
}

@Composable
internal fun PartialAccessBanner(onPickMore: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(AppTheme.colors.tint, RoundedCornerShape(14.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.gallery_partial), color = AppTheme.colors.onTint)
        AppButton(stringResource(R.string.gallery_pick_more), onPickMore, Modifier.fillMaxWidth(), ButtonKind.OUTLINED)
    }
}

@Composable
internal fun LoadingPanel() {
    Column(
        Modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.gallery_loading), color = AppTheme.colors.muted)
    }
}

@Composable
internal fun LoadFailedPanel(onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.gallery_load_failed), color = AppTheme.colors.danger, textAlign = TextAlign.Center)
        AppButton(stringResource(R.string.gallery_retry), onRetry, kind = ButtonKind.OUTLINED)
    }
}

@Composable
internal fun EmptyGalleryPanel() {
    EmptyState(
        icon = AppIcons.Picture,
        title = stringResource(R.string.gallery_empty_title),
        message = stringResource(R.string.gallery_empty_message),
        modifier = Modifier.padding(vertical = 48.dp),
    )
}
