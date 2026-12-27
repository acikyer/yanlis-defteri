package com.yanlisdefteri.app.ui.tagging

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val LOG_TAG = "Tagging"

private data class Local(
    val busy: TaggingBusy = TaggingBusy(),
    val error: TaggingError? = null,
    val solutionError: TaggingError? = null,
    val finished: Boolean = false,
)

private sealed interface Load {
    data object Loading : Load

    data object Failed : Load

    data class Ready(
        val data: Loaded,
    ) : Load
}

private fun solutionBusy(
    busy: TaggingBusy,
    on: Boolean,
) = busy.copy(solution = on)

private fun failed(error: TaggingError): Exception.(Local) -> Local = { it.copy(error = error) }

class TaggingViewModel(
    private val gateway: TaggingGateway,
    val questionId: String,
    private val savedState: SavedStateHandle,
    private val today: () -> LocalDate = LocalDate::now,
    startPage: TagPage = TagPage.INFO,
) : ViewModel() {
    private val attempt = MutableStateFlow(0)
    private val local = MutableStateFlow(Local())
    private var shown = TaggingUiState()
    private var attaching: Job? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    private val load: Flow<Load> = attempt.flatMapLatest { loadOnce() }

    val state: StateFlow<TaggingUiState> =
        combine(
            load,
            savedState.getStateFlow(DRAFT_KEY, ""),
            savedState.getStateFlow(SOLUTION_KEY, ""),
            local,
        ) { load, json, solution, local ->
            render(load, decodeDraft(json), solution.isNotEmpty(), local)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, TaggingUiState())

    init {
        // Taslak bir kez yazıldıysa ekran yeniden kuruluyordur; kullanıcı sayfaya geri zorlanmaz.
        if (startPage != TagPage.INFO && savedState.get<String>(DRAFT_KEY).isNullOrEmpty()) {
            savedState.put(TaggingDraft(page = startPage))
        }
        savedState.pendingSolution()?.let(::attach)
    }

    private fun loadOnce(): Flow<Load> =
        flow {
            emit(Load.Loading)
            val last = gateway.lastBookAndTest()
            emitAll(
                combine(gateway.observe(questionId), gateway.books, gateway.topics) { info, books, topics ->
                    Load.Ready(Loaded(info, books, last, topics))
                },
            )
        }.catch {
            Log.w(LOG_TAG, "load", it)
            emit(Load.Failed)
        }

    private fun render(
        load: Load,
        draft: TaggingDraft,
        pending: Boolean,
        local: Local,
    ): TaggingUiState {
        val state =
            when (load) {
                Load.Loading -> TaggingUiState(status = LoadStatus.LOADING, dirty = draft.hasInput)
                Load.Failed -> TaggingUiState(status = LoadStatus.FAILED, dirty = draft.hasInput)
                is Load.Ready -> uiState(load.data, draft, today())
            }
        // Silinen soru ekran kapanana kadar "bulunamadı" diye görünmesin.
        val leaving = local.busy.deleting || local.finished
        if (state.status != LoadStatus.MISSING || !leaving) shown = state
        return shown.copy(
            busy = local.busy,
            error = local.error,
            solutionError = local.solutionError.takeIf { pending && !local.busy.solution },
            dirty = shown.dirty || (pending && shown.status != LoadStatus.MISSING),
            finished = local.finished,
        )
    }

    fun onEvent(event: TaggingEvent) {
        when (event) {
            is TaggingEvent.Edit -> edit(event)
            is TaggingEvent.Command -> run(event)
            is TaggingEvent.ShareResult -> local.update { it.copy(error = event.error) }
        }
    }

    private fun edit(event: TaggingEvent.Edit) {
        val busy = local.value.busy
        // Kaydedilen ya da silinen soru artık değişmez.
        val locked = busy.saving || busy.deleting || local.value.finished
        // Kitap eklenirken penceresi kapanmaz.
        val closing = event is TaggingEvent.SetNewBookName && event.name == null && busy.book
        if (locked || closing) return
        // Eski bir kitap ya da kayıt hatası yeni işlemin yanında kalmasın.
        if (event is TaggingEvent.OpenPage || event is TaggingEvent.SetNewBookName) local.update { it.copy(error = null) }
        savedState.put(reduce(savedState.draft(), state.value, event))
    }

    private fun run(event: TaggingEvent.Command) {
        val current = state.value
        when (event) {
            TaggingEvent.Retry -> {
                attempt.update { it + 1 }
            }

            // Kamera dönüşünde ekran henüz yükleniyor olabilir; fotoğraf yine de saklanır.
            is TaggingEvent.AttachSolution -> {
                attach(event.source)
            }

            TaggingEvent.RetrySolution -> {
                savedState.pendingSolution()?.let(::attach)
            }

            TaggingEvent.DropSolution -> {
                if (!current.busy.solution) savedState[SOLUTION_KEY] = ""
            }

            else -> {
                if (!current.busy.writing && !current.finished) runOnLoaded(event, current)
            }
        }
    }

    private fun attach(source: SolutionSource) {
        val key = source.encode()
        val previous = attaching
        if (previous?.isActive == true && savedState.get<String>(SOLUTION_KEY) == key) return
        savedState.holdSolution(key)
        attaching =
            write(::solutionBusy, { it.copy(solutionError = source.failure(this)) }) {
                previous?.join()
                local.update { it.copy(busy = solutionBusy(it.busy, true), solutionError = null) }
                val before = savedState.solutionBefore(key) { gateway.observe(questionId).first()?.solutionPath }
                gateway.attachSolution(questionId, source, before)
                if (savedState.get<String>(SOLUTION_KEY) == key) savedState[SOLUTION_KEY] = ""
            }
    }

    private fun runOnLoaded(
        event: TaggingEvent.Command,
        current: TaggingUiState,
    ) {
        if (current.status != LoadStatus.READY) return
        when (event) {
            TaggingEvent.AddBook -> {
                addBook(current)
            }

            TaggingEvent.Save -> {
                save(current)
            }

            TaggingEvent.Delete -> {
                write({ busy, on -> busy.copy(deleting = on) }, failed(TaggingError.DELETE)) {
                    gateway.delete(questionId)
                    local.update { it.copy(finished = true) }
                }
            }

            TaggingEvent.RemoveSolution -> {
                write(::solutionBusy, failed(TaggingError.SOLUTION_REMOVE)) {
                    gateway.removeSolution(questionId)
                }
            }

            else -> {
                Unit
            }
        }
    }

    private fun addBook(current: TaggingUiState) {
        val name = current.newBookName?.trim().orEmpty()
        if (!isNewBookName(name, current.books)) return
        write({ busy, on -> busy.copy(book = on) }, failed(TaggingError.BOOK)) {
            val id = gateway.addBook(name, current.tags.subject)
            val added = savedState.draft().onPage(setOf(InfoField.BOOK), state.value.tags.copy(bookId = id))
            savedState.put(added.copy(newBookName = null))
        }
    }

    private fun save(current: TaggingUiState) {
        val tags =
            current.tags.copy(
                test = current.tags.test.trim(),
                questionNumber = current.tags.questionNumber.trim(),
            )
        // Eklenememiş fotoğraf kaydederken kaybolmasın: önce yeniden denenir, olmazsa ekran açık kalır.
        savedState.pendingSolution()?.let(::attach)
        write({ busy, on -> busy.copy(saving = on) }, failed(TaggingError.SAVE)) {
            attaching?.join()
            if (savedState.pendingSolution() == null) {
                gateway.save(questionId, tags, current.touched, current.askTeacher)
                local.update { it.copy(finished = true) }
            }
        }
    }

    private fun write(
        mark: (TaggingBusy, Boolean) -> TaggingBusy,
        report: Exception.(Local) -> Local,
        block: suspend () -> Unit,
    ): Job {
        local.update { it.copy(busy = mark(it.busy, true), error = null) }
        return viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (
                // Depolama hataları türce bilinmiyor; kullanıcıya iletilip yeniden denemesi istenir.
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                Log.w(LOG_TAG, "write", e)
                local.update { e.report(it) }
            } finally {
                local.update { it.copy(busy = mark(it.busy, false)) }
            }
        }
    }

    companion object {
        fun factory(
            gateway: TaggingGateway,
            questionId: String,
            startPage: TagPage = TagPage.INFO,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { TaggingViewModel(gateway, questionId, createSavedStateHandle(), startPage = startPage) }
            }
    }
}
