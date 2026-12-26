package com.yanlisdefteri.app.ui.paper

import com.yanlisdefteri.app.paper.PaperSettings
import com.yanlisdefteri.core.sheet.SheetLayout

data class A4Actions(
    val onOpenSettings: () -> Unit,
    val onSelectLayout: (SheetLayout) -> Unit,
    val onAddQuestions: () -> Unit,
    val onCycleSize: (String) -> Unit,
    val onMove: (Int, Int) -> Unit,
    val onRemove: (String) -> Unit,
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
    val onRetry: () -> Unit,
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
