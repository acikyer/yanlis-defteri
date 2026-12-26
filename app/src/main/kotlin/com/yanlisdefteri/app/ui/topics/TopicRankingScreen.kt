package com.yanlisdefteri.app.ui.topics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.EmptyState
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.components.topLine
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.notebook.NotebookError
import com.yanlisdefteri.app.ui.notebook.NotebookLoading
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.core.curriculum.TopicRef

private val SIDE_PADDING = 20.dp
private val ROW_GAP = 12.dp
private val BAR_WIDTH = 92.dp
private val COUNT_MIN_WIDTH = 26.dp

@Composable
fun TopicRankingScreen(
    state: TopicsUiState,
    onOpenTopic: (String) -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        TopHeader(
            title = stringResource(R.string.topics_ranking_title),
            subtitle = stringResource(R.string.topics_ranking_subtitle),
            onBack = onBack,
        )
        when (state) {
            TopicsUiState.Loading -> NotebookLoading()
            TopicsUiState.Failed -> NotebookError(onRetry)
            is TopicsUiState.Content -> Ranking(state.ranking, state.unassigned.values.sum(), onOpenTopic)
        }
    }
}

@Composable
private fun Ranking(
    ranking: List<MapTopic>,
    unassigned: Int,
    onOpenTopic: (String) -> Unit,
) {
    if (ranking.isEmpty() && unassigned == 0) {
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = AppIcons.Check,
                title = stringResource(R.string.topics_ranking_empty_title),
                message = stringResource(R.string.topics_ranking_empty_message),
                modifier = Modifier.padding(vertical = 48.dp),
            )
        }
        return
    }
    val highest = ranking.firstOrNull()?.pending ?: 0
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val stacked = !namesFitColumn(ranking, constraints.maxWidth)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = SIDE_PADDING)) {
            itemsIndexed(ranking, key = { _, item -> item.ref.topic.id }) { index, item ->
                val line = if (index == 0) Modifier.topLine(AppTheme.colors.line) else Modifier
                RankingRow(item, item.pending.toFloat() / highest, index == 0, stacked, line) { onOpenTopic(item.ref.topic.id) }
            }
            if (unassigned > 0) {
                item {
                    Text(
                        stringResource(R.string.topics_unassigned, unassigned),
                        Modifier.padding(vertical = 12.dp),
                        style = AppTheme.typography.bodyLarge,
                        color = AppTheme.colors.ink,
                    )
                }
            }
        }
    }
}

@Composable
private fun namesFitColumn(
    ranking: List<MapTopic>,
    width: Int,
): Boolean {
    val name = rememberWidestWord(ranking.map { it.ref.topic.name }, LocalTextStyle.current.copy(fontWeight = FontWeight.Medium))
    val subject = rememberWidestWord(ranking.map { it.ref.subject.displayName }, AppTheme.typography.bodyMedium)
    val count =
        rememberWidestWord(
            ranking.map { it.pending.toString() },
            AppTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        )
    return with(LocalDensity.current) {
        // Compose her ölçüyü ayrı yuvarlar; toplamı yuvarlamak birkaç piksel sapar.
        val fixed = 2 * (SIDE_PADDING.roundToPx() + ROW_GAP.roundToPx()) + BAR_WIDTH.roundToPx()
        val others = fixed + maxOf(count, COUNT_MIN_WIDTH.roundToPx())
        maxOf(name, subject) <= width - others
    }
}

@Composable
private fun RankingRow(
    summary: MapTopic,
    fraction: Float,
    highlighted: Boolean,
    stacked: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    val state = stringResource(R.string.topics_state_pending, summary.pending)
    val rowModifier =
        modifier
            .fillMaxWidth()
            .bottomLine(colors.line)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { stateDescription = state }
            .heightIn(min = 64.dp)
            .padding(vertical = 8.dp)
    if (stacked) {
        Column(rowModifier, verticalArrangement = Arrangement.Center) {
            TopicTitle(summary.ref)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ROW_GAP)) {
                TopicBar(fraction, highlighted, Modifier.weight(1f))
                PendingCount(summary.pending)
            }
        }
    } else {
        Row(rowModifier, Arrangement.spacedBy(ROW_GAP), Alignment.CenterVertically) {
            TopicTitle(summary.ref, Modifier.weight(1f))
            TopicBar(fraction, highlighted, Modifier.width(BAR_WIDTH))
            PendingCount(summary.pending)
        }
    }
}

@Composable
private fun TopicTitle(
    ref: TopicRef,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(ref.topic.name, fontWeight = FontWeight.Medium, color = AppTheme.colors.ink)
        Text(ref.subject.displayName, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.muted)
    }
}

@Composable
private fun PendingCount(pending: Int) {
    Text(
        pending.toString(),
        Modifier.widthIn(min = COUNT_MIN_WIDTH).clearAndSetSemantics {},
        style = AppTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = AppTheme.colors.ink,
        textAlign = TextAlign.End,
    )
}
