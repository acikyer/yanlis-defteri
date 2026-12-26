package com.yanlisdefteri.app.review

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import kotlin.math.abs

internal const val CARD_TAG = "review-card"
private const val SWIPE_FRACTION = 0.33f
private const val TILT = 1.2f
private const val SWIPE_TILT = 6f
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
private fun SwipeCard(
    state: ReviewUiState.Card,
    actions: ReviewActions,
) {
    var offset by remember { mutableFloatStateOf(0f) }
    var width by remember { mutableIntStateOf(0) }
    val drag = rememberDraggableState { offset += it }
    val tilt = if (state.showBack) TILT else -TILT
    Box(
        Modifier
            .fillMaxSize()
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 30.dp)
            .testTag(CARD_TAG)
            .onSizeChanged { width = it.width }
            .draggable(
                state = drag,
                orientation = Orientation.Horizontal,
                enabled = !state.saving,
                onDragStopped = {
                    if (width > 0 && abs(offset) >= width * SWIPE_FRACTION) {
                        actions.onMark(state.card.questionId, offset > 0)
                    }
                    animate(offset, 0f) { value, _ -> offset = value }
                },
            ),
    ) {
        val moving =
            Modifier.fillMaxSize().graphicsLayer {
                translationX = offset
                rotationZ = tilt + if (width > 0) offset / width * SWIPE_TILT else 0f
            }
        if (state.showBack) {
            CardBack(state.card, { actions.onTurn(false) }, moving)
        } else {
            CardFront(state.card, state.today, { actions.onTurn(true) }, moving)
        }
    }
}

@Composable
private fun DeckFooter(
    state: ReviewUiState.Card,
    onMark: (Long, Boolean) -> Unit,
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
                modifier = message.background(colors.warningSurface, RoundedCornerShape(12.dp)).padding(12.dp),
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
    onMark: (Long, Boolean) -> Unit,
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
    onMark: (Long, Boolean) -> Unit,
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
