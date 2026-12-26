package com.yanlisdefteri.app.ui.notebook

/** Defter ekranının dışarı bildirdiği olaylar. */
data class NotebookActions(
    val onSearch: () -> Unit,
    val onFilter: () -> Unit,
    val onTeacherList: () -> Unit,
    val onSelectSubject: (NotebookFilter) -> Unit,
    val onOpenQuestion: (Long) -> Unit,
    val onToggle: (Long) -> Unit,
    val onSelectAll: () -> Unit,
    val onClearSelection: () -> Unit,
    val onTag: () -> Unit,
    val onMakeA4: (List<Long>) -> Unit,
    val onRetry: () -> Unit,
    val onDismissNotice: () -> Unit,
)
