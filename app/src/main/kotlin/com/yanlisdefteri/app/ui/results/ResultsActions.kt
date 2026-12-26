package com.yanlisdefteri.app.ui.results

data class ResultsActions(
    val onBack: () -> Unit,
    val onEdit: (questionId: Long) -> Unit,
    val onDuplicate: (questionId: Long) -> Unit,
    val onRetake: (photoId: Long) -> Unit,
    val onKeepAnyway: (photoId: Long) -> Unit,
    val onSplit: (photoId: Long) -> Unit,
    val onSave: (questionIds: List<Long>) -> Unit,
    val onRetry: () -> Unit,
)
