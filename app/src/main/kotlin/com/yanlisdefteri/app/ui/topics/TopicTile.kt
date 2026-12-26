package com.yanlisdefteri.app.ui.topics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.theme.AppTheme

internal val TILE_GAP = 8.dp
internal val TILE_PADDING = 10.dp

@Composable
internal fun TopicTile(
    summary: TopicSummary,
    onOpenTopic: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tone = AppTheme.colors.tileTone(summary.level)
    val state = tileState(summary)
    val action =
        if (summary.level == TopicLevel.NONE) {
            Modifier
        } else {
            Modifier.clickable(role = Role.Button) { onOpenTopic(summary.topic.id) }
        }
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(10.dp))
                .background(tone.container)
                .then(action)
                .semantics(mergeDescendants = true) { if (state != null) stateDescription = state }
                .heightIn(min = 93.dp)
                .padding(TILE_PADDING),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(summary.topic.name, style = AppTheme.typography.labelMedium, fontWeight = FontWeight.Medium, color = tone.content)
        TileValue(summary, tone)
    }
}

@Composable
private fun TileValue(
    summary: TopicSummary,
    tone: TileTone,
) {
    val modifier = Modifier.padding(top = 6.dp)
    if (summary.pending > 0) {
        // Sayı durum açıklamasında okunur; iki kez söylenmesin.
        Text(
            summary.pending.toString(),
            modifier.clearAndSetSemantics {},
            style = AppTheme.typography.headlineMedium,
            color = tone.content,
        )
    } else {
        val label = if (summary.level == TopicLevel.DONE) R.string.topics_tile_done else R.string.topics_tile_none
        Text(stringResource(label), modifier, style = AppTheme.typography.labelMedium, color = tone.content)
    }
}

@Composable
private fun tileState(summary: TopicSummary): String? =
    when (summary.level) {
        TopicLevel.WEAKEST -> stringResource(R.string.topics_state_weakest, summary.pending)
        TopicLevel.HIGH, TopicLevel.MEDIUM -> stringResource(R.string.topics_state_pending, summary.pending)
        TopicLevel.DONE -> stringResource(R.string.topics_state_done)
        TopicLevel.NONE -> null
    }
