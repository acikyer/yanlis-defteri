package com.yanlisdefteri.app.ui.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.ConfirmDialog
import com.yanlisdefteri.app.ui.components.StatusBarIcons
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val NIGHT_ARGB = 0xFF0D1230
private const val FADED_WHITE_ARGB = 0x66FFFFFF
private val Night = Color(NIGHT_ARGB)
private val FadedWhite = Color(FADED_WHITE_ARGB)
private const val PANEL_SHARE = 0.55f
private val SidePanelWidth = 300.dp
private val SideLayoutWidth = 560.dp
private val ButtonGap = 10.dp

// "Çerçeveyi" sözcüğünün 1,0 yazı ölçeğinde kalın metin dahil genişliği, düğmenin iç boşluğu ve simgesi.
private val LongestWord = 81.dp
private val ButtonPadding = 32.dp
private val ButtonIcon = 31.dp

@Composable
fun CropScreen(
    state: CropUiState,
    onEvent: (CropEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    StatusBarIcons(darkIcons = false)
    val ready = state as? CropUiState.Ready
    Column(modifier.fillMaxSize().background(Night)) {
        CropHeader(ready, onEvent)
        val rest = Modifier.background(AppTheme.colors.background)
        when (state) {
            CropUiState.Loading -> {
                LoadingBox(rest)
            }

            CropUiState.Missing -> {
                MessageBox(stringResource(R.string.edit_photo_missing_title), stringResource(R.string.edit_missing_message), rest)
            }

            CropUiState.Failed -> {
                MessageBox(
                    stringResource(R.string.edit_failed_title),
                    stringResource(R.string.edit_failed_message),
                    rest,
                    onRetry = { onEvent(CropEvent.Retry) },
                )
            }

            is CropUiState.Ready -> {
                CropContent(state, onEvent)
            }
        }
    }
    if (ready != null) CropDialogs(ready, onEvent)
}

@Composable
private fun CropHeader(
    state: CropUiState.Ready?,
    onEvent: (CropEvent) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconButton(AppIcons.Close, stringResource(R.string.edit_close), { onEvent(CropEvent.Close) }, tint = Color.White)
        Text(
            stringResource(R.string.edit_crop_title),
            modifier = Modifier.weight(1f).semantics { heading() },
            style = AppTheme.typography.titleLarge,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        val canUndo = state != null && !state.locked && state.draft.history.isNotEmpty()
        AppIconButton(
            icon = AppIcons.Undo,
            contentDescription = stringResource(R.string.edit_undo),
            onClick = { onEvent(CropEvent.Undo) },
            tint = if (canUndo) Color.White else FadedWhite,
            enabled = canUndo,
        )
    }
}

@Composable
private fun CropContent(
    state: CropUiState.Ready,
    onEvent: (CropEvent) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight && maxWidth >= SideLayoutWidth) {
            val panelWidth = minOf(SidePanelWidth, maxWidth / 2)
            Row(Modifier.fillMaxSize()) {
                CropCanvas(state, onEvent, Modifier.weight(1f).fillMaxHeight())
                CropPanel(state, onEvent, Modifier.width(panelWidth).fillMaxHeight())
            }
        } else {
            val panelLimit = maxHeight * PANEL_SHARE
            Column(Modifier.fillMaxSize()) {
                CropCanvas(state, onEvent, Modifier.weight(1f).fillMaxWidth())
                CropPanel(state, onEvent, Modifier.heightIn(max = panelLimit))
            }
        }
    }
}

@Composable
private fun CropPanel(
    state: CropUiState.Ready,
    onEvent: (CropEvent) -> Unit,
    modifier: Modifier,
) {
    val count = state.draft.frames.size
    Column(
        modifier
            .fillMaxWidth()
            .background(AppTheme.colors.background)
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val found = stringResource(R.string.edit_crop_found, count)
        val hint = stringResource(R.string.edit_crop_hint)
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(found) }
                append(" $hint")
            },
            style = AppTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal),
            color = AppTheme.colors.ink,
        )
        if (state.stale) {
            Text(
                stringResource(R.string.edit_crop_stale),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = AppTheme.typography.titleSmall,
                color = AppTheme.colors.ink,
            )
        }
        FrameButtons(state, onEvent)
        if (state.saveFailed) {
            Text(stringResource(R.string.edit_split_failed), color = AppTheme.colors.danger)
        }
        AppButton(
            text =
                when {
                    state.saving -> stringResource(R.string.edit_saving)
                    count == 1 -> stringResource(R.string.edit_split_one)
                    else -> stringResource(R.string.edit_split_many, count)
                },
            onClick = { onEvent(CropEvent.Split) },
            modifier = Modifier.fillMaxWidth(),
            icon = AppIcons.Crop,
            enabled = !state.locked,
        )
    }
}

/** Yer daralınca önce simgeler kalkar, sonra düğmeler alt alta dizilir; yoksa sözcük ortadan bölünür. */
@Composable
private fun FrameButtons(
    state: CropUiState.Ready,
    onEvent: (CropEvent) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val half = (maxWidth - ButtonGap) / 2
        val needed = LongestWord * LocalDensity.current.fontScale + ButtonPadding
        val icons = half >= needed + ButtonIcon
        if (half < needed) {
            Column(verticalArrangement = Arrangement.spacedBy(ButtonGap)) {
                AddFrameButton(state, onEvent, icons, Modifier.fillMaxWidth())
                DeleteFrameButton(state, onEvent, icons, Modifier.fillMaxWidth())
            }
        } else {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(ButtonGap)) {
                val share = Modifier.weight(1f).fillMaxHeight()
                AddFrameButton(state, onEvent, icons, share)
                DeleteFrameButton(state, onEvent, icons, share)
            }
        }
    }
}

@Composable
private fun AddFrameButton(
    state: CropUiState.Ready,
    onEvent: (CropEvent) -> Unit,
    icons: Boolean,
    modifier: Modifier,
) {
    AppButton(
        stringResource(R.string.edit_add_frame),
        { onEvent(CropEvent.Edit(CropDraft::add)) },
        modifier,
        ButtonKind.TONAL,
        AppIcons.Plus.takeIf { icons },
        enabled = !state.locked,
    )
}

@Composable
private fun DeleteFrameButton(
    state: CropUiState.Ready,
    onEvent: (CropEvent) -> Unit,
    icons: Boolean,
    modifier: Modifier,
) {
    AppButton(
        stringResource(R.string.edit_delete_frame),
        { onEvent(CropEvent.Edit(CropDraft::delete)) },
        modifier,
        ButtonKind.TONAL,
        AppIcons.Close.takeIf { icons },
        enabled = !state.locked && state.draft.frames.size > 1,
    )
}

@Composable
private fun CropDialogs(
    state: CropUiState.Ready,
    onEvent: (CropEvent) -> Unit,
) {
    val dismiss = { onEvent(CropEvent.DismissDialog) }
    when (state.dialog) {
        CropDialog.DISCARD -> {
            ConfirmDialog(
                title = stringResource(R.string.edit_discard_title),
                message = stringResource(R.string.edit_crop_discard_message),
                confirmText = stringResource(R.string.edit_discard_confirm),
                dismissText = stringResource(R.string.edit_discard_dismiss),
                onConfirm = { onEvent(CropEvent.Discard) },
                onDismiss = dismiss,
                destructive = true,
            )
        }

        CropDialog.DELETE_QUESTIONS -> {
            ConfirmDialog(
                title = stringResource(R.string.edit_delete_title, state.removedQuestions),
                message = stringResource(R.string.edit_delete_message),
                confirmText = stringResource(R.string.edit_delete_confirm),
                dismissText = stringResource(R.string.edit_delete_dismiss),
                onConfirm = { onEvent(CropEvent.ConfirmDelete) },
                onDismiss = dismiss,
                destructive = true,
            )
        }

        null -> {
            Unit
        }
    }
}
