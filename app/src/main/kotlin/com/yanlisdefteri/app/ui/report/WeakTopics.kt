package com.yanlisdefteri.app.ui.report

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.report.TopicCount
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.components.handRing
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
internal fun WeakTopics(
    topics: List<TopicCount>,
    onTopicClick: (String) -> Unit,
) {
    Text(
        text = stringResource(R.string.report_weak_topics),
        style = AppTheme.typography.titleLarge,
        color = AppTheme.colors.ink,
        modifier = Modifier.padding(top = 28.dp, bottom = 4.dp).semantics { heading() },
    )
    if (topics.isEmpty()) {
        Text(
            text = stringResource(R.string.report_no_topics),
            style = AppTheme.typography.bodyMedium,
            color = AppTheme.colors.muted,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    topics.forEachIndexed { index, topic -> TopicRow(topic, ringed = index == 0, onTopicClick) }
}

@Composable
private fun TopicRow(
    topic: TopicCount,
    ringed: Boolean,
    onTopicClick: (String) -> Unit,
) {
    val description = stringResource(R.string.report_topic_description, topic.name, topic.count)
    val open = { onTopicClick(topic.name) }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .bottomLine(AppTheme.colors.line)
                .clickable(onClick = open)
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                    onClick {
                        open()
                        true
                    }
                }.heightIn(min = 62.dp)
                .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = topic.count.toString(),
            modifier =
                Modifier
                    .widthIn(min = 46.dp)
                    .then(if (ringed) Modifier.handRing(strokeWidth = 2.4.dp) else Modifier)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = AppTheme.colors.ink,
            textAlign = TextAlign.Center,
        )
        Text(topic.name, Modifier.weight(1f), fontWeight = FontWeight.Medium, color = AppTheme.colors.ink)
        Icon(AppIcons.Next, contentDescription = null, modifier = Modifier.size(20.dp), tint = AppTheme.colors.muted)
    }
}
