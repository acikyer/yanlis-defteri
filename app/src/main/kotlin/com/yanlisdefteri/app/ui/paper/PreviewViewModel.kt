package com.yanlisdefteri.app.ui.paper

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yanlisdefteri.app.paper.PaperEntry
import com.yanlisdefteri.app.paper.PaperItem
import com.yanlisdefteri.app.paper.PaperPdf
import com.yanlisdefteri.app.paper.PaperRequest
import com.yanlisdefteri.app.paper.PaperSettings
import com.yanlisdefteri.app.paper.SaveResult
import com.yanlisdefteri.app.paper.autoTitle
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

private data class Source(
    val entries: List<PaperEntry>,
    val settings: PaperSettings,
    val attempt: Int,
)

/** [fixedIds] doluysa hazırlanan kâğıda dokunmadan yalnız o sorular basılır. */
class PreviewViewModel(
    private val dependencies: PaperDependencies,
    fixedIds: List<Long>,
) : ViewModel() {
    private val mutable = MutableStateFlow(PreviewState())
    private val attempts = MutableStateFlow(0)
    private var generation = 0
    private var saveJob: Job? = null

    val state: StateFlow<PreviewState> = mutable.asStateFlow()

    init {
        val entries =
            if (fixedIds.isEmpty()) {
                dependencies.draft.entries
            } else {
                flowOf(fixedIds.distinct().map { PaperEntry(it) })
            }
        viewModelScope.launch {
            combine(entries, dependencies.settingsStore.settings, attempts, ::Source)
                .distinctUntilChanged()
                .collectLatest(::build)
        }
    }

    fun retry() = attempts.update { it + 1 }

    fun toggleGrey() = mutable.update { it.copy(grey = !it.grey) }

    fun readyPdf(): PaperPdf? = (state.value.content as? PreviewContent.Ready)?.pdf

    fun whatsAppIntent(): Intent? {
        val pdf = readyPdf() ?: return null
        val intent = attempt("Paylaşma hazırlanamadı") { dependencies.sharer.whatsAppIntent(pdf) }
        if (intent == null) shareFailed()
        return intent
    }

    fun shareFailed() = mutable.update { it.copy(message = PreviewMessage.ShareFailed) }

    fun permissionDenied() = mutable.update { it.copy(message = PreviewMessage.PermissionDenied) }

    fun save(kind: SaveKind) {
        val pdf = readyPdf()
        if (pdf == null || state.value.saving) return
        mutable.update { it.copy(saving = true, message = null) }
        saveJob =
            viewModelScope.launch {
                val message = export(pdf, kind)
                currentCoroutineContext().ensureActive()
                mutable.update { it.copy(saving = false, message = message) }
            }
    }

    private suspend fun export(
        pdf: PaperPdf,
        kind: SaveKind,
    ): PreviewMessage {
        val result =
            attempt("Kaydedilemedi") {
                val exporter = dependencies.exporter
                if (kind == SaveKind.PDF) exporter.savePdf(pdf) else exporter.saveImages(pdf)
            }
        return if (result is SaveResult.Saved) {
            PreviewMessage.Saved(result.location, result.count, kind)
        } else {
            PreviewMessage.SaveFailed
        }
    }

    private suspend fun build(source: Source) {
        saveJob?.cancel()
        mutable.update { it.copy(content = PreviewContent.Making, saving = false, message = null) }
        val content = attempt("PDF hazırlanamadı") { make(source) } ?: PreviewContent.Failed
        // İptale uymayan bir üretici eski kâğıdı geri getirmesin.
        currentCoroutineContext().ensureActive()
        mutable.update { it.copy(content = content) }
    }

    private suspend fun make(source: Source): PreviewContent {
        val found = dependencies.questions.byIds(source.entries.map { it.questionId }).associateBy { it.id }
        val items = source.entries.mapNotNull { entry -> found[entry.questionId]?.let { PaperItem(it, entry.scale) } }
        if (items.isEmpty()) return PreviewContent.Empty
        val questions = items.map { it.question }
        val request =
            PaperRequest(
                items = items,
                settings = source.settings,
                title = source.settings.customTitle ?: autoTitle(questions),
                date = LocalDate.now(dependencies.clock),
            )
        val pdf = dependencies.pdfMaker.make(request)
        return PreviewContent.Ready(pdf, ++generation, questions.count { it.lowQuality })
    }

    companion object {
        fun factory(
            dependencies: PaperDependencies,
            fixedIds: List<Long>,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { PreviewViewModel(dependencies, fixedIds) }
            }
    }
}
