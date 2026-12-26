package com.yanlisdefteri.app.ui.topics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

@Composable
fun RepeatedMistakeBanner(
    mistake: RepeatedMistake,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .bottomLine(colors.line)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 64.dp)
                .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.width(64.dp), contentAlignment = Alignment.Center) {
            Icon(AppIcons.Bell, contentDescription = null, modifier = Modifier.size(28.dp), tint = colors.danger)
        }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.topics_banner_title, mistake.topicName, mistake.count),
                style = AppTheme.typography.titleMedium,
                color = colors.ink,
            )
            Text(stringResource(R.string.topics_banner_action), style = AppTheme.typography.bodyMedium, color = colors.muted)
        }
        Icon(AppIcons.Next, contentDescription = null, modifier = Modifier.size(22.dp), tint = colors.muted)
    }
}
