package com.yanlisdefteri.app.ui.paper

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yanlisdefteri.app.paper.PaperEntry
import com.yanlisdefteri.app.paper.PaperQuestion
import com.yanlisdefteri.app.paper.PaperSettings
import com.yanlisdefteri.core.sheet.QuestionSize
import com.yanlisdefteri.core.sheet.SheetLayout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val ROUTE_IDS_ADDED = "routeIdsAdded"

data class A4Item(
    val id: String,
    val name: String,
    /** Ekran okuyucunun okuduğu ad; aynı konudaki sorular birbirinden ayrılır. */
    val spokenName: String,
    val question: PaperQuestion,
    val size: QuestionSize,
)

data class A4State(
    val loading: Boolean = true,
    val items: List<A4Item> = emptyList(),
    val layout: SheetLayout = SheetLayout.TWO_COLUMN,
    val showQrCode: Boolean = true,
    val loadFailed: Boolean = false,
    val saveFailed: Boolean = false,
)

private data class Loaded(
    val questions: Map<String, PaperQuestion> = emptyMap(),
    val failed: Boolean = false,
)

class A4ViewModel(
    private val dependencies: PaperDependencies,
    routeIds: List<String>,
    savedState: SavedStateHandle,
) : ViewModel() {
    private val draft = dependencies.draft
    private val store = dependencies.settingsStore
    private val loaded = MutableStateFlow(Loaded())
    private val reload = MutableStateFlow(0)
    private val settingsFailed = MutableStateFlow(false)

    val state: StateFlow<A4State> =
        combine(draft.entries, loaded, store.settings, settingsFailed, dependencies.draftSaveFailed, ::toState)
            .stateIn(viewModelScope, SharingStarted.Eagerly, A4State())

    init {
        if (savedState.get<Boolean>(ROUTE_IDS_ADDED) != true) {
            draft.add(routeIds)
            savedState[ROUTE_IDS_ADDED] = true
        }
        viewModelScope.launch {
            val ids = draft.entries.map { entries -> entries.map { it.questionId }.toSet() }.distinctUntilChanged()
            combine(ids, reload) { current, _ -> current }.collectLatest(::load)
        }
    }

    /** Ekrana her dönüşte çağrılır; defterde silinen ya da değişen sorular yansır. */
    fun refresh() {
        loaded.update { it.copy(failed = false) }
        reload.update { it + 1 }
    }

    fun remove(id: String) = draft.remove(id)

    fun move(
        from: Int,
        to: Int,
    ) = draft.move(from, to)

    fun cycleSize(id: String) {
        val current = draft.entries.value.firstOrNull { it.questionId == id } ?: return
        draft.setSize(id, current.size.next())
    }

    fun selectLayout(layout: SheetLayout) = changeSettings { store.setLayout(layout) }

    fun setQrCode(show: Boolean) = changeSettings { store.setShowQrCode(show) }

    private fun changeSettings(write: suspend () -> Unit) {
        viewModelScope.launch {
            settingsFailed.value = attempt("Ayar kaydedilemedi") { write() } == null
        }
    }

    private suspend fun load(ids: Set<String>) {
        val found = attempt("Sorular okunamadı") { dependencies.questions.byIds(ids.toList()).associateBy { it.id } }
        if (found == null) {
            loaded.update { it.copy(failed = true) }
            return
        }
        loaded.value = Loaded(found)
        val missing = ids - found.keys
        if (missing.isNotEmpty()) {
            val queued = draft.entries.value.map { it.questionId }
            draft.retain(queued.toSet() - missing)
        }
    }

    private fun toState(
        entries: List<PaperEntry>,
        loaded: Loaded,
        settings: PaperSettings,
        settingsFailed: Boolean,
        draftFailed: Boolean,
    ): A4State =
        A4State(
            loading = !loaded.failed && entries.any { it.questionId !in loaded.questions },
            items = items(entries, loaded.questions),
            layout = settings.layout,
            showQrCode = settings.showQrCode,
            loadFailed = loaded.failed,
            saveFailed = settingsFailed || draftFailed,
        )

    private fun items(
        entries: List<PaperEntry>,
        questions: Map<String, PaperQuestion>,
    ): List<A4Item> {
        val known = entries.mapNotNull { entry -> questions[entry.questionId]?.let { it to entry.size } }
        val repeated =
            known
                .groupingBy { it.first.title }
                .eachCount()
                .filterValues { it > 1 }
                .keys
        return known.mapIndexed { index, (question, size) ->
            val name = question.title
            val spoken = if (name in repeated) "$name, ${index + 1}. soru" else name
            A4Item(question.id, name, spoken, question, size)
        }
    }

    companion object {
        fun factory(
            dependencies: PaperDependencies,
            routeIds: List<String>,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { A4ViewModel(dependencies, routeIds, createSavedStateHandle()) }
            }
    }
}

private fun QuestionSize.next(): QuestionSize =
    when (this) {
        QuestionSize.NORMAL -> QuestionSize.LARGE
        QuestionSize.LARGE -> QuestionSize.SMALL
        QuestionSize.SMALL -> QuestionSize.NORMAL
    }
