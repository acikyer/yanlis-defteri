package com.yanlisdefteri.app.ui.paper

import android.content.Context
import com.yanlisdefteri.app.paper.DataPaperQuestions
import com.yanlisdefteri.app.paper.DataPaperSettingsStore
import com.yanlisdefteri.app.paper.FilePaperDraft
import com.yanlisdefteri.app.paper.export.AndroidPdfPageRenderer
import com.yanlisdefteri.app.paper.export.AssetFontSource
import com.yanlisdefteri.app.paper.export.CachedPaperPdfMaker
import com.yanlisdefteri.app.paper.export.FileProviderPaperSharer
import com.yanlisdefteri.app.paper.export.MediaStorePaperExporter
import com.yanlisdefteri.app.paper.export.needsStoragePermission
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.data.DataContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.time.Clock

/** Uygulama ömründe bir kez çağrılır: taslak, ayarlar ve PDF kilidi tek örnek olmalı. */
fun paperDependencies(
    data: DataContainer,
    context: Context,
    clock: Clock,
    curriculum: Flow<Curriculum>,
): PaperDependencies {
    val app = context.applicationContext
    val draft = FilePaperDraft(File(app.filesDir, "paper/draft.txt"))
    val renderer = AndroidPdfPageRenderer(Dispatchers.IO)
    return PaperDependencies(
        questions = DataPaperQuestions(data.questions, data.books, data.files, curriculum),
        settingsStore =
            DataPaperSettingsStore(data.settings, data.files, File(app.cacheDir, "logo-picks"), app.contentResolver),
        draft = draft,
        draftSaveFailed = draft.saveFailed,
        pdfMaker = CachedPaperPdfMaker(app.cacheDir, Dispatchers.Default, AssetFontSource(app.assets)),
        pageRenderer = renderer,
        exporter = MediaStorePaperExporter(app, renderer, Dispatchers.IO),
        sharer = FileProviderPaperSharer(app),
        clock = clock,
        needsStoragePermission = { needsStoragePermission(app) },
    )
}
