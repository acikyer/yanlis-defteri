package com.yanlisdefteri.app.ui.tagging

import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.ChipGrid
import com.yanlisdefteri.core.model.Subject

@Composable
fun SubjectGrid(
    selected: Subject?,
    onSelect: (Subject) -> Unit,
    modifier: Modifier = Modifier,
) {
    val names = Subject.entries.associateWith { subjectLabel(it) }
    ChipGrid(
        options = Subject.entries,
        label = { names.getValue(it) },
        isSelected = { it == selected },
        onClick = onSelect,
        modifier = modifier.selectableGroup(),
    )
}

/** Uzun resmi ders adı düğmeye sığmadığı için bazı derslerde kısaltılır. */
@Composable
fun subjectLabel(subject: Subject): String =
    when (subject) {
        Subject.HISTORY -> stringResource(R.string.tagging_subject_history)
        Subject.RELIGION -> subject.shortName
        else -> subject.displayName
    }
