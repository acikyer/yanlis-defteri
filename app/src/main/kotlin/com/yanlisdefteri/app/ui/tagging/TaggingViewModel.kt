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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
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
    val finished: Boolean = false,
)

private sealed interface Load {
    data object Loading : Load

    data object Failed : Load

    data class Ready(
        val data: Loaded,
    ) : Load
}

class TaggingViewModel(
    private val gateway: TaggingGateway,
    private val questionId: Long,
    private val savedState: SavedStateHandle,
    private val today: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    private val attempt = MutableStateFlow(0)
    private val local = MutableStateFlow(Local())
    private var shown = TaggingUiState()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val load: Flow<Load> = attempt.flatMapLatest { loadOnce() }

    val state: StateFlow<TaggingUiState> =
        combine(load, savedState.getStateFlow(DRAFT_KEY, ""), local) { load, json, local ->
            render(load, decodeDraft(json), local)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, TaggingUiState())

    private fun loadOnce(): Flow<Load> =
        flow {
            emit(Load.Loading)
            val last = gateway.lastBookAndTest()
            emitAll(
                combine(gateway.observe(questionId), gateway.books) { info, books ->
                    Load.Ready(Loaded(info, books, last))
                },
            )
        }.catch {
            Log.w(LOG_TAG, "load", it)
            emit(Load.Failed)
        }

    private fun render(
        load: Load,
        draft: TaggingDraft,
        local: Local,
    ): TaggingUiState {
        val state =
            when (load) {
                Load.Loading -> TaggingUiState(status = LoadStatus.LOADING)
                Load.Failed -> TaggingUiState(status = LoadStatus.FAILED)
                is Load.Ready -> gateway.uiState(load.data, draft, today())
            }
        // Silinen soru ekran kapanana kadar "bulunamadı" diye görünmesin.
        val leaving = local.busy.deleting || local.finished
        if (state.status != LoadStatus.MISSING || !leaving) shown = state
        return shown.copy(busy = local.busy, error = local.error, finished = local.finished)
    }

    fun onEvent(event: TaggingEvent) {
        when (event) {
            is TaggingEvent.Edit -> edit(event)
            is TaggingEvent.Command -> run(event)
        }
    }

    private fun edit(event: TaggingEvent.Edit) {
        // Eski bir kitap ya da kayıt hatası yeni işlemin yanında kalmasın.
        if (event is TaggingEvent.OpenPage || event is TaggingEvent.SetNewBookName) local.update { it.copy(error = null) }
        savedState.put(gateway.reduce(savedState.draft(), state.value, event))
    }

    private fun run(event: TaggingEvent.Command) {
        val current = state.value
        when (event) {
            TaggingEvent.Retry -> {
                attempt.update { it + 1 }
            }

            // Kamera dönüşünde ekran henüz yükleniyor olabilir; fotoğraf yine de saklanır.
            is TaggingEvent.AttachSolution -> {
                write(TaggingError.SOLUTION, { busy, on -> busy.copy(solution = on) }) {
                    gateway.attachSolution(questionId, event.source)
                }
            }

            else -> {
                if (!current.busy.writing && !current.finished) runOnLoaded(event, current)
            }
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
                write(TaggingError.DELETE, { busy, on -> busy.copy(deleting = on) }) {
                    gateway.delete(questionId)
                    local.update { it.copy(finished = true) }
                }
            }

            TaggingEvent.RemoveSolution -> {
                write(TaggingError.SOLUTION, { busy, on -> busy.copy(solution = on) }) {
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
        write(TaggingError.BOOK, { busy, on -> busy.copy(book = on) }) {
            val id = gateway.addBook(name, current.tags.subject)
            val added = savedState.draft().onPage(setOf(TagField.BOOK), state.value.tags.copy(bookId = id))
            savedState.put(added.copy(newBookName = null))
        }
    }

    private fun save(current: TaggingUiState) {
        val tags =
            current.tags.copy(
                test = current.tags.test.trim(),
                questionNumber = current.tags.questionNumber.trim(),
            )
        write(TaggingError.SAVE, { busy, on -> busy.copy(saving = on) }) {
            gateway.save(questionId, tags, current.askTeacher)
            local.update { it.copy(finished = true) }
        }
    }

    private fun write(
        failure: TaggingError,
        mark: (TaggingBusy, Boolean) -> TaggingBusy,
        block: suspend () -> Unit,
    ) {
        local.update { it.copy(busy = mark(it.busy, true), error = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (
                // Depolama hataları türce bilinmiyor; kullanıcıya iletilip yeniden denemesi istenir.
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                Log.w(LOG_TAG, failure.name, e)
                local.update { it.copy(error = failure) }
            } finally {
                local.update { it.copy(busy = mark(it.busy, false)) }
            }
        }
    }

    companion object {
        fun factory(
            gateway: TaggingGateway,
            questionId: Long,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { TaggingViewModel(gateway, questionId, createSavedStateHandle()) }
            }
    }
}
