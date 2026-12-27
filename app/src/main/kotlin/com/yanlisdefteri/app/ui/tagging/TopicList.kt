package com.yanlisdefteri.app.ui.tagging

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

/** Seçim kuralı (tek ya da çoklu) çağırana aittir; [multiSelect] yalnız erişilebilirlik rolünü değiştirir. */
@Composable
fun TopicList(
    topics: List<TopicOption>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    multiSelect: Boolean = false,
) {
    Column(modifier.fillMaxWidth()) {
        topics.groupBy { it.unit }.forEach { (unit, unitTopics) ->
            if (unit != null) {
                Text(
                    text = unit,
                    style = AppTheme.typography.titleSmall,
                    color = AppTheme.colors.muted,
                    modifier = Modifier.padding(top = 14.dp, bottom = 4.dp).semantics { heading() },
                )
            }
            unitTopics.forEach { topic ->
                TopicRow(topic.name, topic.id in selected, multiSelect) { onToggle(topic.id) }
            }
        }
    }
}

@Composable
private fun TopicRow(
    name: String,
    selected: Boolean,
    multiSelect: Boolean,
    onClick: () -> Unit,
) {
    val color = if (selected) AppTheme.colors.accent else AppTheme.colors.ink
    val choice =
        if (multiSelect) {
            Modifier.toggleable(value = selected, role = Role.Checkbox) { onClick() }
        } else {
            Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .bottomLine(AppTheme.colors.line)
                .then(choice)
                .heightIn(min = 48.dp)
                .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            modifier = Modifier.weight(1f),
            color = color,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        if (selected) {
            Icon(AppIcons.Check, contentDescription = null, modifier = Modifier.size(22.dp), tint = color)
        }
    }
}
