package com.yanlisdefteri.app.ui.edit

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json

private const val SETTINGS_KEY = "edit_settings"
private const val TOOL_KEY = "edit_tool"

/** Kaydedilmemiş ayarları süreç ölümüne karşı tutar. */
internal class EditDraft(
    private val saved: SavedStateHandle,
) {
    var tool: EditTool
        get() = saved.get<String>(TOOL_KEY)?.let(EditTool::valueOf) ?: EditTool.SHADOW
        set(value) {
            saved[TOOL_KEY] = value.name
        }

    fun restore(source: EditSource): EditUiState.Ready {
        val settings = saved.get<String>(SETTINGS_KEY)?.let { Json.decodeFromString<EditSettings>(it) }
        return EditUiState.Ready(source, settings ?: source.settings, tool)
    }

    fun store(state: EditUiState.Ready?) {
        if (state == null) return
        saved[SETTINGS_KEY] = if (state.dirty) Json.encodeToString(state.settings) else null
    }

    fun clear() {
        saved[SETTINGS_KEY] = null
    }
}

internal val MutableStateFlow<EditUiState>.ready: EditUiState.Ready?
    get() = value as? EditUiState.Ready

internal fun MutableStateFlow<EditUiState>.updateReady(transform: (EditUiState.Ready) -> EditUiState.Ready) {
    update { if (it is EditUiState.Ready) transform(it) else it }
}
