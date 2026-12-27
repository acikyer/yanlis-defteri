package com.yanlisdefteri.app.ui.gallery

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.components.BottomActionBar
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.components.WideGridCells
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val COLUMNS = 3
private val WIDE_CELL = 130.dp
private const val STACKED_FONT_SCALE = 1.3f

data class GalleryActions(
    val onBack: () -> Unit,
    val onOpenCamera: () -> Unit,
    val onPickPdf: () -> Unit,
    val onToggle: (Long) -> Unit,
    val onRequestPermission: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onPickFromSystem: () -> Unit,
    val onRetry: () -> Unit,
    val onSubmit: () -> Unit,
)

@Composable
fun GalleryContent(
    state: GalleryUiState,
    permanentlyDenied: Boolean,
    loadThumbnail: suspend (Uri, Int) -> Bitmap?,
    actions: GalleryActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        GalleryHeader(actions)
        LazyVerticalGrid(
            columns = WideGridCells(COLUMNS, WIDE_CELL),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            notices(state, permanentlyDenied, actions)
            itemsIndexed(state.items, key = { _, photo -> photo.key }) { index, photo ->
                GalleryCell(
                    photo = photo,
                    position = index + 1,
                    selectionNumber = state.numbers[photo.key],
                    blurry = state.measured[photo.key] == true,
                    enabled = !state.importing,
                    loadThumbnail = loadThumbnail,
                    onToggle = { actions.onToggle(photo.key) },
                )
            }
        }
        // İzin yokken ve seçim de yokken işlenecek bir şey olmadığından alt çubuk gösterilmez.
        if (state.access != GalleryAccess.NONE || state.items.isNotEmpty()) GalleryBottomBar(state, actions.onSubmit)
    }
}

@Composable
private fun GalleryHeader(actions: GalleryActions) {
    // Büyük yazıda düğme başlığı sıkıştırıp sözcüğü böldüğü için alta alınır.
    val stacked = LocalDensity.current.fontScale > STACKED_FONT_SCALE
    TopHeader(
        title = stringResource(R.string.gallery_title),
        subtitle = stringResource(R.string.gallery_subtitle),
        onBack = actions.onBack,
    ) {
        if (!stacked) PdfButton(actions.onPickPdf)
        AppIconButton(
            icon = AppIcons.Camera,
            contentDescription = stringResource(R.string.gallery_open_camera),
            onClick = actions.onOpenCamera,
            tint = AppTheme.colors.accent,
        )
    }
    if (stacked) PdfButton(actions.onPickPdf, Modifier.fillMaxWidth().padding(horizontal = 18.dp))
}

@Composable
private fun PdfButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppButton(stringResource(R.string.gallery_from_pdf), onClick, modifier, ButtonKind.TONAL)
}

private fun LazyGridScope.notices(
    state: GalleryUiState,
    permanentlyDenied: Boolean,
    actions: GalleryActions,
) {
    fun notice(
        key: String,
        content: @Composable () -> Unit,
    ) = item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }

    when {
        state.access == GalleryAccess.NONE -> notice("permission") { PermissionPanel(permanentlyDenied, actions) }
        state.access == GalleryAccess.PARTIAL -> notice("partial") { PartialAccessBanner(actions.onRequestPermission) }
    }
    when {
        state.loading -> {
            notice("loading") { LoadingPanel() }
        }

        state.loadFailed -> {
            notice("failed") { LoadFailedPanel(actions.onRetry) }
        }

        state.access != null && state.access != GalleryAccess.NONE && state.items.isEmpty() -> {
            notice("empty") { EmptyGalleryPanel() }
        }
    }
}

@Composable
private fun GalleryBottomBar(
    state: GalleryUiState,
    onSubmit: () -> Unit,
) {
    val count = state.selection.size
    BottomActionBar {
        Text(
            text = summaryText(state),
            style = AppTheme.typography.bodyMedium,
            color = AppTheme.colors.muted,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        state.failure?.let { failure ->
            val message =
                when (failure) {
                    GalleryFailure.ALL_UNREADABLE -> R.string.gallery_all_unreadable
                    GalleryFailure.NOT_SAVED -> R.string.gallery_import_failed
                }
            Text(stringResource(message), color = AppTheme.colors.danger)
        }
        if (state.importing) {
            Text(stringResource(R.string.gallery_importing), color = AppTheme.colors.ink)
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        AppButton(
            text = stringResource(R.string.gallery_submit, count),
            onClick = onSubmit,
            modifier = Modifier.fillMaxWidth(),
            enabled = count > 0 && !state.importing,
        )
    }
}

@Composable
private fun summaryText(state: GalleryUiState): String {
    val count = state.selection.size
    return when {
        count == 0 -> stringResource(R.string.gallery_none_selected)
        state.measuring -> stringResource(R.string.gallery_summary_measuring, count)
        state.blurryCount == 0 -> stringResource(R.string.gallery_summary_sharp, count)
        else -> stringResource(R.string.gallery_summary_blurry, count, state.blurryCount)
    }
}
