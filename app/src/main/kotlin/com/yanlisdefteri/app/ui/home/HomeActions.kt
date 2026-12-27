package com.yanlisdefteri.app.ui.home

data class HomeActions(
    val onTakePhoto: () -> Unit,
    val onOpenGallery: () -> Unit,
    val onScanQr: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onRestoreBackup: () -> Unit,
    val onOpenQueue: () -> Unit,
    val onOpenResults: () -> Unit,
    val onMakeA4: () -> Unit,
    val onReview: () -> Unit,
    val onOpenTopic: (String) -> Unit,
    val onStartExam: () -> Unit,
    val onRetry: () -> Unit,
    val onDismissCorrupt: (String) -> Unit,
)
