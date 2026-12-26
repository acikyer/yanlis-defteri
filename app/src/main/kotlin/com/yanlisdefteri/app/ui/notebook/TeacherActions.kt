package com.yanlisdefteri.app.ui.notebook

data class TeacherActions(
    val onBack: () -> Unit,
    val onOpenQuestion: (String) -> Unit,
    val onAsked: (String) -> Unit,
    val onUndo: () -> Unit,
    val onDismissUndo: () -> Unit,
    val onDismissError: () -> Unit,
    val onSendAsPdf: (List<String>) -> Unit,
    val onRetry: () -> Unit,
)
