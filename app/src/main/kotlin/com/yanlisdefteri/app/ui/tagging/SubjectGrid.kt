package com.yanlisdefteri.app.ui.tagging

import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.yanlisdefteri.app.ui.components.ChipGrid
import com.yanlisdefteri.core.model.Subject

@Composable
fun SubjectGrid(
    selected: Subject?,
    onSelect: (Subject) -> Unit,
    modifier: Modifier = Modifier,
) {
    ChipGrid(
        options = Subject.entries,
        label = { it.mediumName },
        isSelected = { it == selected },
        onClick = onSelect,
        modifier = modifier.selectableGroup(),
    )
}
