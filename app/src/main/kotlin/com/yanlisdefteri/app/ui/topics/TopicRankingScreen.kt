package com.yanlisdefteri.app.ui.topics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
fun TopicRankingScreen(
    state: TopicsUiState,
    onOpenTopic: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        TopHeader(
            title = stringResource(R.string.topics_ranking_title),
            subtitle = stringResource(R.string.topics_ranking_subtitle),
            onBack = onBack,
        )
        when (state) {
            TopicsUiState.Loading -> LoadingIndicator()
            is TopicsUiState.Content -> Ranking(state.ranking, state.unassigned.values.sum(), onOpenTopic)
        }
    }
}

@Composable
private fun Ranking(
    ranking: List<TopicSummary>,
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp)) {
        itemsIndexed(ranking, key = { _, item -> item.topic.id }) { index, item ->
            val line = if (index == 0) Modifier.topLine(AppTheme.colors.line) else Modifier
            RankingRow(item, item.pending.toFloat() / highest, index == 0, line) { onOpenTopic(item.topic.id) }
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

@Composable
private fun RankingRow(
    summary: TopicSummary,
    fraction: Float,
    highlighted: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    val state = stringResource(R.string.topics_state_pending, summary.pending)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .bottomLine(colors.line)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { stateDescription = state }
                .heightIn(min = 64.dp)
                .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(summary.topic.name, fontWeight = FontWeight.Medium, color = colors.ink)
            Text(summary.topic.subject.displayName, style = AppTheme.typography.bodyMedium, color = colors.muted)
        }
        TopicBar(fraction, highlighted, Modifier.width(92.dp))
        Text(
            summary.pending.toString(),
            Modifier.widthIn(min = 26.dp).clearAndSetSemantics {},
            style = AppTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.ink,
            textAlign = TextAlign.End,
        )
    }
}
