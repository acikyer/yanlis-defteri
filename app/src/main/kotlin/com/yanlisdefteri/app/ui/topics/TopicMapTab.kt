package com.yanlisdefteri.app.ui.topics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.ChipGrid
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.core.model.Subject

private const val COLUMNS = 3
private const val LARGE_FONT_COLUMNS = 2
private const val LARGE_FONT_SCALE = 1.3f

@Composable
internal fun TopicMapTab(
    content: TopicsUiState.Content,
    subject: Subject,
    onSelectSubject: (Subject) -> Unit,
    onOpenTopic: (String) -> Unit,
) {
    // Büyük yazıda üç sütun sözcükleri ortadan böler.
    val columns = if (LocalDensity.current.fontScale > LARGE_FONT_SCALE) LARGE_FONT_COLUMNS else COLUMNS
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
    ) {
        ChipGrid(Subject.entries, { it.shortName }, { it == subject }, onSelectSubject, columns = columns)
        SubjectSummary(content, subject, Modifier.padding(vertical = 12.dp))
        TileGrid(content.topics.filter { it.topic.subject == subject }, columns, onOpenTopic)
        Legend(Modifier.padding(top = 14.dp))
    }
}

@Composable
private fun SubjectSummary(
    content: TopicsUiState.Content,
    subject: Subject,
    modifier: Modifier = Modifier,
) {
    val own = content.topics.filter { it.topic.subject == subject }
    val pending = own.sumOf { it.pending }
    val top = content.ranking.firstOrNull { it.topic.subject == subject }
    val text =
        if (top == null) {
            val empty = own.all { it.level == TopicLevel.NONE }
            buildAnnotatedString {
                append(stringResource(if (empty) R.string.topics_summary_none else R.string.topics_summary_done))
            }
        } else {
            val count = stringResource(R.string.topics_summary_pending, pending)
            val most = stringResource(R.string.topics_summary_top, top.topic.name)
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(count) }
                append(' ')
                append(most)
            }
        }
    Text(text, modifier, style = AppTheme.typography.bodyLarge, color = AppTheme.colors.ink)
}

@Composable
private fun TileGrid(
    topics: List<TopicSummary>,
    columns: Int,
    onOpenTopic: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        topics.chunked(columns).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { TopicTile(it, onOpenTopic, Modifier.weight(1f).fillMaxHeight()) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Legend(modifier: Modifier = Modifier) {
    val entries =
        listOf(
            TopicLevel.WEAKEST to R.string.topics_legend_weakest,
            TopicLevel.HIGH to R.string.topics_legend_high,
            TopicLevel.MEDIUM to R.string.topics_legend_medium,
            TopicLevel.DONE to R.string.topics_legend_done,
            TopicLevel.NONE to R.string.topics_legend_none,
        )
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        entries.forEach { (level, label) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(14.dp).background(AppTheme.colors.tileTone(level).container, RoundedCornerShape(4.dp)))
                Text(stringResource(label), style = AppTheme.typography.bodySmall, color = AppTheme.colors.muted)
            }
        }
    }
}
