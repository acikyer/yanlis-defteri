package com.yanlisdefteri.app.review

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.ProgressBar
import com.yanlisdefteri.app.ui.components.StatusBarIcons
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val NEAR_ALPHA = 0.74f
private const val FAR_ALPHA = 0.5f
private const val STACKED_FONT_SCALE = 1.3f

/** Bunun altındaki yükseklikte (yatay ekran) kart ezilmesin diye ekran kayar. */
private val MIN_DECK_HEIGHT = 520.dp

@Composable
internal fun CardDeck(
    state: ReviewUiState.Card,
    actions: ReviewActions,
) {
    StatusBarIcons(darkIcons = false)
    BoxWithConstraints(Modifier.fillMaxSize().background(AppTheme.colors.hero).statusBarsPadding()) {
        val height = maxOf(maxHeight, MIN_DECK_HEIGHT)
        Column(Modifier.verticalScroll(rememberScrollState()).height(height)) {
            DeckHeader(state, actions.onClose)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (!state.showBack) CardShadow(PaddingValues(start = 36.dp, end = 36.dp, top = 38.dp, bottom = 8.dp), FAR_ALPHA)
                CardShadow(PaddingValues(start = 28.dp, end = 28.dp, top = 28.dp, bottom = 18.dp), NEAR_ALPHA)
                key(state.card.questionId) { SwipeCard(state, actions) }
            }
            DeckFooter(state, actions.onMark)
        }
    }
}

@Composable
private fun DeckHeader(
    state: ReviewUiState.Card,
    onClose: () -> Unit,
) {
    val colors = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppIconButton(AppIcons.Close, stringResource(R.string.review_close), onClose, tint = colors.onHero)
        ProgressBar(
            progress = state.position.toFloat() / state.total,
            modifier = Modifier.weight(1f),
            trackColor = colors.brandDeep,
            fillColor = colors.onHero,
        )
        Text(
            text = stringResource(R.string.review_position, state.position, state.total),
            style = AppTheme.typography.titleSmall,
            color = colors.onHero,
        )
    }
}

@Composable
private fun CardShadow(
    inset: PaddingValues,
    alpha: Float,
) {
    Box(
        Modifier
            .fillMaxSize()
            .padding(inset)
            .background(AppTheme.colors.surface.copy(alpha = alpha), RoundedCornerShape(18.dp)),
    )
}

@Composable
private fun DeckFooter(
    state: ReviewUiState.Card,
    onMark: (String, Boolean) -> Unit,
) {
    val colors = AppTheme.colors
    Column(
        Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Küçük ekranda karta yer kalsın diye hata, ipucunun yerine geçer.
        val message = Modifier.fillMaxWidth()
        if (state.saveFailed) {
            Text(
                text = stringResource(R.string.review_save_failed),
                modifier =
                    message
                        .background(colors.warningSurface, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                style = AppTheme.typography.bodyMedium,
                color = colors.ink,
                textAlign = TextAlign.Center,
            )
        } else {
            Text(
                text = stringResource(if (state.showBack) R.string.review_hint_back else R.string.review_hint_front),
                modifier = message,
                style = AppTheme.typography.bodyMedium,
                color = colors.onHero,
                textAlign = TextAlign.Center,
            )
        }
        MarkButtons(state, onMark)
    }
}

@Composable
private fun MarkButtons(
    state: ReviewUiState.Card,
    onMark: (String, Boolean) -> Unit,
) {
    val failed: @Composable (Modifier) -> Unit = { MarkButton(state, false, onMark, it) }
    val solved: @Composable (Modifier) -> Unit = { MarkButton(state, true, onMark, it) }
    // Büyük yazıda yan yana iki düğmede sözcükler ortadan bölünüyor.
    if (LocalDensity.current.fontScale >= STACKED_FONT_SCALE) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            failed(Modifier.fillMaxWidth())
            solved(Modifier.fillMaxWidth())
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            failed(Modifier.weight(1f).heightIn(min = 60.dp))
            solved(Modifier.weight(1f).heightIn(min = 60.dp))
        }
    }
}

@Composable
private fun MarkButton(
    state: ReviewUiState.Card,
    solved: Boolean,
    onMark: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    AppButton(
        text = stringResource(if (solved) R.string.review_solved else R.string.review_failed),
        onClick = { onMark(state.card.questionId, solved) },
        modifier = modifier,
        kind = if (solved) ButtonKind.SUCCESS else ButtonKind.DANGER,
        icon = if (solved) AppIcons.Check else AppIcons.Close,
        enabled = !state.saving,
    )
}
