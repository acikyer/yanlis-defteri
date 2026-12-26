package com.yanlisdefteri.app.ui.paper

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yanlisdefteri.app.paper.PaperSettings
import com.yanlisdefteri.app.paper.autoTitle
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
)

class PaperSettingsViewModel(
    private val dependencies: PaperDependencies,
) : ViewModel() {
    private val store = dependencies.settingsStore
    private val mutable = MutableStateFlow(PaperSettingsState(LocalDate.now(dependencies.clock)))
    private var importJob: Job? = null
    private var unsavedLogo: File? = null

    val state: StateFlow<PaperSettingsState> = mutable.asStateFlow()

    init {
        viewModelScope.launch {
            val current = store.settings.first()
            mutable.update { it.copy(settings = current, title = current.customTitle.orEmpty()) }
            loadAutomaticTitle()
        }
    }

    fun setTitle(title: String) = mutable.update { it.copy(title = title) }

    fun change(change: (PaperSettings) -> PaperSettings) = mutable.update { it.copy(settings = it.settings?.let(change)) }

    fun pickLogo(source: Uri) {
        importJob?.cancel()
        mutable.update { it.copy(importingLogo = true, logoFailed = false) }
        importJob =
            viewModelScope.launch {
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
            val done =
                attempt("Ayarlar kaydedilemedi") {
                    // Düzen ve karekod A4 ekranına aittir; güncel değerleri korunur.
                    val current = store.settings.first()
                    store.save(edited.copy(template = current.template, showQrCode = current.showQrCode, customTitle = title))
                }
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
                autoTitle(dependencies.questions.byIds(ids))
            } ?: return
        mutable.update { it.copy(automaticTitle = title) }
    }

    companion object {
        fun factory(dependencies: PaperDependencies): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { PaperSettingsViewModel(dependencies) }
            }
    }
}
