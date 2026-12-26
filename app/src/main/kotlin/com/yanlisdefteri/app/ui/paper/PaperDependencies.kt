package com.yanlisdefteri.app.ui.paper

import com.yanlisdefteri.app.paper.PaperDraft
import com.yanlisdefteri.app.paper.PaperExporter
import com.yanlisdefteri.app.paper.PaperPdfMaker
import com.yanlisdefteri.app.paper.PaperQuestions
import com.yanlisdefteri.app.paper.PaperSettingsStore
import com.yanlisdefteri.app.paper.PaperSharer
import com.yanlisdefteri.app.paper.PdfPageRenderer
import kotlinx.coroutines.flow.StateFlow
import java.time.Clock

data class PaperDependencies(
    val questions: PaperQuestions,
    val settingsStore: PaperSettingsStore,
    val draft: PaperDraft,
    /** [com.yanlisdefteri.app.paper.FilePaperDraft.saveFailed]. */
    val draftSaveFailed: StateFlow<Boolean>,
    val pdfMaker: PaperPdfMaker,
    val pageRenderer: PdfPageRenderer,
    val exporter: PaperExporter,
    val sharer: PaperSharer,
    val clock: Clock,
    val needsStoragePermission: () -> Boolean,
)
