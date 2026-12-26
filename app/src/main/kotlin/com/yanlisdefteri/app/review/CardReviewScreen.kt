package com.yanlisdefteri.app.review

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.icons.AppIcons

@Composable
fun CardReviewScreen(
    state: ReviewUiState,
    actions: ReviewActions,
    modifier: Modifier = Modifier,
) {
    BackHandler {
        if (state is ReviewUiState.Card && state.showBack) actions.onTurn(false) else actions.onClose()
    }
    Box(modifier.fillMaxSize()) {
        when (state) {
            ReviewUiState.Loading -> {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            }

            ReviewUiState.LoadError -> {
                LoadFailed(actions)
            }

            ReviewUiState.Empty -> {
                NothingDue(actions)
            }

            is ReviewUiState.Card -> {
                CardDeck(state, actions)
            }

            is ReviewUiState.Done -> {
                Finished(state, actions)
            }
        }
    }
}

@Composable
private fun Message(
    icon: ImageVector,
    title: String,
    message: String,
    buttons: @Composable () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center,
    ) {
        EmptyState(icon, title, message, Modifier.padding(vertical = 32.dp), buttons)
    }
}

@Composable
private fun HomeButton(
    actions: ReviewActions,
    kind: ButtonKind,
) {
    AppButton(stringResource(R.string.review_go_home), actions.onClose, Modifier.fillMaxWidth(), kind)
}

@Composable
private fun LoadFailed(actions: ReviewActions) {
    Message(AppIcons.Cards, stringResource(R.string.review_error_title), stringResource(R.string.review_error_message)) {
        AppButton(stringResource(R.string.review_retry), actions.onRetry, Modifier.fillMaxWidth())
        HomeButton(actions, ButtonKind.TONAL)
    }
}

@Composable
private fun NothingDue(actions: ReviewActions) {
    Message(AppIcons.Cards, stringResource(R.string.review_empty_title), stringResource(R.string.review_empty_message)) {
        HomeButton(actions, ButtonKind.PRIMARY)
    }
}

@Composable
private fun Finished(
    state: ReviewUiState.Done,
    actions: ReviewActions,
) {
    val title =
        when {
            state.goalReached -> R.string.review_done_goal
            state.hasMore -> R.string.review_done_round
            else -> R.string.review_done_all
        }
    val summary = stringResource(R.string.review_done_summary, state.solved, state.failed)
    Message(AppIcons.Check, stringResource(title), summary) {
        if (state.hasMore) {
            AppButton(stringResource(R.string.review_continue), actions.onContinue, Modifier.fillMaxWidth())
        }
        HomeButton(actions, if (state.hasMore) ButtonKind.TONAL else ButtonKind.PRIMARY)
    }
}
