package com.yanlisdefteri.app.ui.topics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private val BELL_WIDTH = 64.dp
private val NEXT_SIZE = 22.dp
private val GAP = 16.dp

@Composable
fun RepeatedMistakeBanner(
    mistake: RepeatedMistake,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val title = stringResource(R.string.topics_banner_title, mistake.topicName, mistake.count)
    val action = stringResource(R.string.topics_banner_action)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .bottomLine(colors.line)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(vertical = 12.dp),
    ) {
        val widest =
            maxOf(
                rememberWidestWord(listOf(title), AppTheme.typography.titleMedium),
                rememberWidestWord(listOf(action), AppTheme.typography.bodyMedium),
            )
        val stacked =
            with(LocalDensity.current) {
                val others = BELL_WIDTH.roundToPx() + NEXT_SIZE.roundToPx() + 2 * GAP.roundToPx()
                widest > constraints.maxWidth - others
            }
        if (stacked) {
            Column {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Bell()
                    Next()
                }
                BannerText(title, action)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GAP)) {
                Bell()
                BannerText(title, action, Modifier.weight(1f))
                Next()
            }
        }
    }
}

@Composable
private fun Bell() {
    Box(Modifier.width(BELL_WIDTH), contentAlignment = Alignment.Center) {
        Icon(AppIcons.Bell, contentDescription = null, modifier = Modifier.size(28.dp), tint = AppTheme.colors.danger)
    }
}

@Composable
private fun Next() {
    Icon(AppIcons.Next, contentDescription = null, modifier = Modifier.size(NEXT_SIZE), tint = AppTheme.colors.muted)
}

@Composable
private fun BannerText(
    title: String,
    action: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(title, style = AppTheme.typography.titleMedium, color = AppTheme.colors.ink)
        Text(action, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.muted)
    }
}
