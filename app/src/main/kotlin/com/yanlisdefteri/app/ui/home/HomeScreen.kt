package com.yanlisdefteri.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.components.StatusBarIcons
import com.yanlisdefteri.app.ui.components.gridBackground
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val SIDE_BY_SIDE_FONT_SCALE = 1.15f

@Composable
fun HomeScreen(
    state: HomeUiState,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    StatusBarIcons(darkIcons = false)
    Column(modifier.fillMaxSize()) {
        val hasQuestions = state is HomeUiState.Ready && state.summary.savedCount > 0
        HomeHeader(showScan = hasQuestions, actions = actions)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            when (state) {
                HomeUiState.Loading -> HomeLoading()
                HomeUiState.Error -> HomeError(actions.onRetry)
                is HomeUiState.Ready -> HomeContent(state.summary, state.dismissFailed, actions)
            }
        }
    }
}

@Composable
private fun HomeHeader(
    showScan: Boolean,
    actions: HomeActions,
) {
    val colors = AppTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .gridBackground(colors.hero)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.app_name),
                style = AppTheme.typography.headlineSmall,
                color = colors.onHero,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            if (showScan) {
                AppIconButton(AppIcons.QrCode, stringResource(R.string.home_scan_qr), actions.onScanQr, tint = colors.onHero)
            }
            AppIconButton(AppIcons.Settings, stringResource(R.string.home_settings), actions.onOpenSettings, tint = colors.onHero)
        }
        CaptureButtons(actions, Modifier.padding(end = 8.dp))
    }
}

@Composable
private fun CaptureButtons(
    actions: HomeActions,
    modifier: Modifier,
) {
    val photo: @Composable (Modifier) -> Unit = {
        AppButton(stringResource(R.string.home_take_photo), actions.onTakePhoto, it, ButtonKind.LIGHT, AppIcons.Camera)
    }
    val gallery: @Composable (Modifier) -> Unit = {
        AppButton(stringResource(R.string.home_gallery), actions.onOpenGallery, it, ButtonKind.SECONDARY, AppIcons.Picture)
    }
    // Büyük yazıda yan yana düğmeler sözcüğü ortadan böler.
    if (LocalDensity.current.fontScale > SIDE_BY_SIDE_FONT_SCALE) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            photo(Modifier.fillMaxWidth())
            gallery(Modifier.fillMaxWidth())
        }
    } else {
        Row(modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            photo(Modifier.weight(1f).fillMaxHeight())
            gallery(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun HomeLoading() {
    val label = stringResource(R.string.home_loading)
    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.semantics { contentDescription = label })
    }
}

@Composable
private fun HomeError(onRetry: () -> Unit) {
    EmptyState(
        icon = AppIcons.Book,
        title = stringResource(R.string.home_error_title),
        message = stringResource(R.string.home_error_message),
        modifier = Modifier.padding(vertical = 40.dp),
    ) {
        AppButton(stringResource(R.string.home_retry), onRetry, Modifier.padding(top = 8.dp))
    }
}
