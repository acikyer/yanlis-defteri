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
    private val photoId: Long,
    private val questionId: Long?,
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

    fun consumeDone() = update { it.copy(done = false, saving = false) }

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
        // Süreç sürükleme ortasında öldüyse yarım kalan adım kapatılır.
        val draft = saved.get<String>(DRAFT_KEY)?.let { Json.decodeFromString<CropDraft>(it).endDrag() }
        return CropUiState.Ready(source.photo, source.frames, draft ?: CropDraft.of(source.frames, questionId))
    }

    private fun edit(change: (CropDraft) -> CropDraft) {
        update { if (it.saving) it else it.copy(draft = change(it.draft), saveFailed = false) }
        val current = mutableState.value as? CropUiState.Ready ?: return
        saved[DRAFT_KEY] = Json.encodeToString(current.draft)
    }

    private fun requestSplit() {
        val current = mutableState.value as? CropUiState.Ready ?: return
        if (current.removedQuestions > 0) update { it.copy(dialog = CropDialog.DELETE_QUESTIONS) } else split()
    }

    private fun split() {
        val current = (mutableState.value as? CropUiState.Ready)?.takeUnless { it.saving } ?: return
        update { it.copy(saving = true, saveFailed = false, dialog = null) }
        viewModelScope.launch {
            attempt { gateway.split(photoId, current.draft.toFrames()) }.fold(
                onSuccess = {
                    saved[DRAFT_KEY] = null
                    update { it.copy(done = true) }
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
            photoId: Long,
            questionId: Long?,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { CropViewModel(gateway, photoId, questionId, createSavedStateHandle()) }
            }
    }
}
