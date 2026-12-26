package com.yanlisdefteri.app.ui.notebook

data class TeacherActions(
    val onBack: () -> Unit,
    val onOpenQuestion: (Long) -> Unit,
    val onAsked: (Long) -> Unit,
    val onUndo: () -> Unit,
    val onDismissUndo: () -> Unit,
    val onDismissError: () -> Unit,
    val onSendAsPdf: (List<Long>) -> Unit,
    val onRetry: () -> Unit,
)
