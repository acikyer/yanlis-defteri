package com.yanlisdefteri.app.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private const val DRAFT_KEY = "edit_crop_draft"

class CropViewModel(
    private val gateway: EditGateway,
    private val photoId: String,
    private val questionId: String?,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutableState = MutableStateFlow<CropUiState>(CropUiState.Loading)
    val state: StateFlow<CropUiState> = mutableState.asStateFlow()

    init {
        load()
    }

    fun onEvent(event: CropEvent) {
        when (event) {
            is CropEvent.Edit -> edit(event.change)
            CropEvent.Undo -> edit(CropDraft::undo)
            CropEvent.Split -> requestSplit()
            CropEvent.ConfirmDelete -> split()
            CropEvent.Close -> update { it.copy(dialog = if (it.dirty && !it.saving) CropDialog.DISCARD else null) }
            CropEvent.DismissDialog -> update { it.copy(dialog = null) }
            CropEvent.Discard -> discard()
            CropEvent.Retry -> load()
        }
    }

    /** Kesimden sonra ekrana dönülürse soruların yeni kimlikleri alınır. */
    fun onResume() {
        val current = mutableState.value as? CropUiState.Ready ?: return
        if (current.finished && !current.done) load()
    }

    fun consumeDone() = update { it.copy(done = false) }

    private fun load() {
        mutableState.value = CropUiState.Loading
        viewModelScope.launch {
            attempt { gateway.loadPhoto(photoId) }.fold(
                onSuccess = { source -> mutableState.value = source?.let(::ready) ?: CropUiState.Missing },
                onFailure = { mutableState.value = CropUiState.Failed },
            )
        }
    }

    private fun ready(source: CropSource): CropUiState.Ready {
        val draft = saved.get<String>(DRAFT_KEY)?.let { Json.decodeFromString<CropDraft>(it) }
        return CropUiState.Ready(source.photo, source.frames, draft ?: CropDraft.of(source.frames, questionId))
    }

    private fun edit(change: (CropDraft) -> CropDraft) {
        val current = (mutableState.value as? CropUiState.Ready)?.takeUnless { it.locked } ?: return
        val draft = change(current.draft)
        update { it.copy(draft = draft, saveFailed = false) }
        // Sürüklerken her harekette yazılmaz; bırakınca yazılır.
        if (draft.dragOrigin == null) saved[DRAFT_KEY] = Json.encodeToString(draft)
    }

    private fun requestSplit() {
        val current = mutableState.value as? CropUiState.Ready ?: return
        if (current.removedQuestions > 0) update { it.copy(dialog = CropDialog.DELETE_QUESTIONS) } else split()
    }

    private fun split() {
        val current = (mutableState.value as? CropUiState.Ready)?.takeUnless { it.locked } ?: return
        update { it.copy(saving = true, saveFailed = false, dialog = null) }
        viewModelScope.launch {
            attempt { gateway.split(photoId, current.draft.toFrames()) }.fold(
                onSuccess = {
                    saved[DRAFT_KEY] = null
                    update { it.copy(saving = false, finished = true, done = true) }
                },
                onFailure = { update { it.copy(saving = false, saveFailed = true) } },
            )
        }
    }

    private fun discard() {
        saved[DRAFT_KEY] = null
        update { it.copy(dialog = null) }
    }

    private fun update(transform: (CropUiState.Ready) -> CropUiState.Ready) {
        mutableState.update { if (it is CropUiState.Ready) transform(it) else it }
    }

    companion object {
        fun factory(
            gateway: EditGateway,
            photoId: String,
            questionId: String?,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { CropViewModel(gateway, photoId, questionId, createSavedStateHandle()) }
            }
    }
}
