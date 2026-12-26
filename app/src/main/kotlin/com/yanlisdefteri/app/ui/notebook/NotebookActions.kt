package com.yanlisdefteri.app.ui.notebook

import com.yanlisdefteri.core.notebook.EntryFilter

/** Defter ekranının dışarı bildirdiği olaylar. */
data class NotebookActions(
    val onSearch: () -> Unit,
    val onFilter: () -> Unit,
    val onTeacherList: () -> Unit,
    val onSelectSubject: (EntryFilter) -> Unit,
    val onOpenQuestion: (String) -> Unit,
    val onToggle: (String) -> Unit,
    val onSelectAll: () -> Unit,
    val onClearSelection: () -> Unit,
    val onTag: () -> Unit,
    val onMakeA4: (List<String>) -> Unit,
    val onRetry: () -> Unit,
    val onDismissNotice: () -> Unit,
)
