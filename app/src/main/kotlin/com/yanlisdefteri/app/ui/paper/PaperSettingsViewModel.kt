package com.yanlisdefteri.app.ui.paper

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yanlisdefteri.app.paper.PaperSettings
import com.yanlisdefteri.core.sheet.SheetFileName
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

data class PaperSettingsState(
    val date: LocalDate,
    /** Depodan okunana kadar null. */
    val settings: PaperSettings? = null,
    val title: String = "",
    val automaticTitle: String = "",
    val importingLogo: Boolean = false,
    val logoFailed: Boolean = false,
    val saving: Boolean = false,
    val saveFailed: Boolean = false,
    val saved: Boolean = false,
    val loadFailed: Boolean = false,
)

class PaperSettingsViewModel(
    private val dependencies: PaperDependencies,
    private val handle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    private val store = dependencies.settingsStore
    private val mutable = MutableStateFlow(PaperSettingsState(LocalDate.now(dependencies.clock)))
    private var importJob: Job? = null
    private var unsavedLogo: File? = null

    val state: StateFlow<PaperSettingsState> = mutable.asStateFlow()

    init {
        load()
    }

    /** Açılışta ve okuma hatasında yeniden denemede çağrılır. */
    fun load() {
        mutable.update { it.copy(loadFailed = false) }
        viewModelScope.launch {
            val current = attempt("Ayarlar okunamadı") { store.settings.first() }
            if (current == null) {
                mutable.update { it.copy(loadFailed = true) }
                return@launch
            }
            val draft = handle.draftSettings(current)
            unsavedLogo = draft.logo?.takeIf { it != current.logo }
            mutable.update { it.copy(settings = draft, title = handle.draftTitle(current)) }
            loadAutomaticTitle()
        }
    }

    fun setTitle(title: String) = edit { it.copy(title = title) }

    fun change(change: (PaperSettings) -> PaperSettings) = edit { it.copy(settings = it.settings?.let(change)) }

    private fun edit(change: (PaperSettingsState) -> PaperSettingsState) {
        mutable.update(change)
        val edited = state.value
        edited.settings?.let { handle.keepDraft(edited.title, it) }
    }

    fun pickLogo(source: Uri) {
        importJob?.cancel()
        mutable.update { it.copy(importingLogo = true, logoFailed = false) }
        importJob =
            viewModelScope.launch {
                // Süreç ölümünden sonra seçici sonucu ayarlar okunmadan gelebilir.
                state.first { it.settings != null }
                val file = attempt("Logo alınamadı") { store.importLogo(source) }
                if (file != null) replaceUnsavedLogo(file)
                mutable.update { it.copy(importingLogo = false, logoFailed = file == null) }
            }
    }

    fun removeLogo() {
        importJob?.cancel()
        replaceUnsavedLogo(null)
        mutable.update { it.copy(importingLogo = false, logoFailed = false) }
    }

    fun save() {
        val edited = state.value.settings
        if (edited == null || state.value.saving || state.value.importingLogo) return
        val title =
            state.value.title
                .trim()
                .ifEmpty { null }
        // Kayıt sürerken ekran kapanırsa onCleared kaydedilen logoyu silmesin.
        val logo = unsavedLogo
        unsavedLogo = null
        mutable.update { it.copy(saving = true, saveFailed = false) }
        viewModelScope.launch {
            val done = attempt("Ayarlar kaydedilemedi") { store.save(edited.copy(customTitle = title)) }
            if (done == null) unsavedLogo = logo
            mutable.update { it.copy(saving = false, saved = done != null, saveFailed = done == null) }
        }
    }

    public override fun onCleared() {
        unsavedLogo?.delete()
        unsavedLogo = null
    }

    private fun replaceUnsavedLogo(file: File?) {
        unsavedLogo?.delete()
        unsavedLogo = file
        change { it.copy(logo = file) }
    }

    private suspend fun loadAutomaticTitle() {
        val title =
            attempt("Otomatik başlık üretilemedi") {
                val ids =
                    dependencies.draft.entries.value
                        .map { it.questionId }
                SheetFileName.defaultTitle(dependencies.questions.byIds(ids).map { it.subject })
            } ?: return
        mutable.update { it.copy(automaticTitle = title) }
    }

    companion object {
        fun factory(dependencies: PaperDependencies): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { PaperSettingsViewModel(dependencies, createSavedStateHandle()) }
            }
    }
}
