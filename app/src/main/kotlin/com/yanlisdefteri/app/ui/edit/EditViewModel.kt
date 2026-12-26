package com.yanlisdefteri.app.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal const val PREVIEW_DELAY_MS = 300L

class EditViewModel(
    private val gateway: EditGateway,
    private val questionId: String,
    saved: SavedStateHandle,
) : ViewModel() {
    private val draft = EditDraft(saved)
    private val mutableState = MutableStateFlow<EditUiState>(EditUiState.Loading)
    val state: StateFlow<EditUiState> = mutableState.asStateFlow()
    private var renderJob: Job? = null

    init {
        load()
    }

    fun onEvent(event: EditEvent) {
        when (event) {
            EditEvent.Retry -> {
                if (mutableState.ready == null) load() else render()
            }

            EditEvent.Save -> {
                applySettings { it.copy(done = true) }
            }

            EditEvent.Crop -> {
                openCrop()
            }

            EditEvent.CommitValue -> {
                if (mutableState.ready?.rendering == true) render()
            }

            EditEvent.Back -> {
                mutableState.updateReady { it.copy(confirmDiscard = it.dirty && !it.saving) }
            }

            EditEvent.DismissDiscard -> {
                mutableState.updateReady { it.copy(confirmDiscard = false) }
            }

            EditEvent.Discard -> {
                draft.clear()
                mutableState.updateReady { it.copy(settings = it.source.settings, confirmDiscard = false) }
            }

            else -> {
                edit(event)
            }
        }
    }

    private fun edit(event: EditEvent) {
        val current = mutableState.ready?.takeUnless { it.locked } ?: return
        if (event is EditEvent.SelectTool) {
            draft.tool = event.tool
            mutableState.updateReady { it.copy(tool = event.tool) }
        }
        val delayMs = if (event is EditEvent.SetValue) PREVIEW_DELAY_MS else 0
        change(current.settingsAfter(event), delayMs)
    }

    /** Kırpmadan ya da soru bilgisinden dönülünce kaynak ve önizleme yenilenir. */
    fun onResume() {
        val left = mutableState.ready ?: return
        if (!left.leaving || left.done || left.cropPhotoId != null) return
        mutableState.updateReady { it.copy(leaving = false) }
        viewModelScope.launch {
            val result = attempt { gateway.load(questionId) }
            val current = mutableState.ready ?: return@launch
            val source = result.getOrNull()
            if (source == null) {
                renderJob?.cancel()
                mutableState.value = if (result.isSuccess) EditUiState.Missing else EditUiState.Failed
                return@launch
            }
            val settings = if (current.dirty) current.settings else source.settings
            mutableState.updateReady { it.copy(source = source, settings = settings) }
            draft.store(mutableState.ready)
            render()
        }
    }

    fun consumeDone() = mutableState.updateReady { it.copy(done = false) }

    fun consumeCrop() = mutableState.updateReady { it.copy(cropPhotoId = null) }

    private fun load() {
        mutableState.value = EditUiState.Loading
        viewModelScope.launch {
            attempt { gateway.load(questionId) }.fold(
                onSuccess = { source ->
                    mutableState.value = source?.let(draft::restore) ?: EditUiState.Missing
                    render()
                },
                onFailure = { mutableState.value = EditUiState.Failed },
            )
        }
    }

    private fun change(
        settings: EditSettings,
        delayMs: Long,
    ) {
        if (mutableState.ready?.settings == settings) return
        mutableState.updateReady { it.copy(settings = settings, saveFailed = false) }
        draft.store(mutableState.ready)
        render(delayMs)
    }

    private fun render(delayMs: Long = 0) {
        renderJob?.cancel()
        val settings = mutableState.ready?.settings ?: return
        mutableState.updateReady { it.copy(rendering = true, previewFailed = false) }
        renderJob =
            viewModelScope.launch {
                delay(delayMs)
                val result = attempt { gateway.preview(questionId, settings) }
                // İptali dinlemeyen bir çağrı yeni sonucun üstüne yazmasın.
                ensureActive()
                mutableState.updateReady {
                    it.copy(
                        preview = result.getOrNull() ?: it.preview,
                        rendering = false,
                        previewFailed = result.isFailure,
                    )
                }
            }
    }

    /** Kaydedilmemiş düzeltme varsa kırpmadan önce kaydedilir. */
    private fun openCrop() {
        val current = mutableState.ready?.takeUnless { it.locked } ?: return
        val open = { state: EditUiState.Ready -> state.copy(cropPhotoId = state.source.photoId) }
        if (current.dirty) applySettings(open) else mutableState.updateReady { open(it).copy(leaving = true) }
    }

    private fun applySettings(onApplied: (EditUiState.Ready) -> EditUiState.Ready) {
        val current = mutableState.ready?.takeUnless { it.locked } ?: return
        mutableState.updateReady { it.copy(saving = true, saveFailed = false) }
        viewModelScope.launch {
            attempt { gateway.apply(questionId, current.settings) }.fold(
                onSuccess = {
                    mutableState.updateReady {
                        val source = it.source.copy(settings = current.settings)
                        onApplied(it.copy(source = source, saving = false, leaving = true))
                    }
                    draft.store(mutableState.ready)
                },
                onFailure = { mutableState.updateReady { it.copy(saving = false, saveFailed = true) } },
            )
        }
    }

    companion object {
        fun factory(
            gateway: EditGateway,
            questionId: String,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { EditViewModel(gateway, questionId, createSavedStateHandle()) }
            }
    }
}
