package com.yanlisdefteri.app.ui.results

data class ResultsActions(
    val onBack: () -> Unit,
    val onEdit: (questionId: String) -> Unit,
    val onDuplicate: (questionId: String) -> Unit,
    val onRetake: (photoId: String) -> Unit,
    val onKeepAnyway: (photoId: String) -> Unit,
    val onRetryPhoto: (photoId: String) -> Unit,
    val onDiscardPhoto: (photoId: String) -> Unit,
    val onSplit: (photoId: String) -> Unit,
    val onSave: (questionIds: List<String>, keepDuplicates: Boolean) -> Unit,
    val onRetry: () -> Unit,
)
