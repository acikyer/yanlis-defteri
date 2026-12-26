package com.yanlisdefteri.app.ui.paper

import com.yanlisdefteri.app.paper.PaperSettings
import com.yanlisdefteri.app.paper.PaperTemplate

data class A4Actions(
    val onOpenSettings: () -> Unit,
    val onSelectTemplate: (PaperTemplate) -> Unit,
    val onAddQuestions: () -> Unit,
    val onCycleScale: (Long) -> Unit,
    val onMove: (Int, Int) -> Unit,
    val onRemove: (Long) -> Unit,
    val onQrCodeChange: (Boolean) -> Unit,
    val onPreview: () -> Unit,
    val onRetry: () -> Unit,
)

data class PaperSettingsActions(
    val onBack: () -> Unit,
    val onTitleChange: (String) -> Unit,
    val onPickLogo: () -> Unit,
    val onRemoveLogo: () -> Unit,
    val onChange: ((PaperSettings) -> PaperSettings) -> Unit,
    val onSave: () -> Unit,
)

data class PreviewActions(
    val onBack: () -> Unit,
    val onToggleGrey: () -> Unit,
    val onRetry: () -> Unit,
    val onWhatsApp: () -> Unit,
    val onPrint: () -> Unit,
    val onSave: (SaveKind) -> Unit,
    val onOpenSettings: () -> Unit,
)
