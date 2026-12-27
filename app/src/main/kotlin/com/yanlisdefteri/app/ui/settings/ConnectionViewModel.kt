package com.yanlisdefteri.app.ui.settings

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.settings.ConnectionSettings
import com.yanlisdefteri.app.settings.ConnectionStore
import com.yanlisdefteri.app.settings.ConnectionTester
import com.yanlisdefteri.core.ai.AiResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

internal const val SAVE_DELAY_MILLIS = 600L
private const val TAG = "ConnectionSettings"

/** [writes] ekrandan uzun yaşar; böylece son yazma ekran kapanınca yarıda kalmaz. */
class ConnectionViewModel(
    private val store: ConnectionStore,
    private val tester: ConnectionTester,
    private val writes: WriteQueue,
    private val localHttpAllowed: Boolean = false,
) : ViewModel() {
    private val initial = ConnectionUiState(localHttpAllowed = localHttpAllowed)
    private val mutableState = MutableStateFlow(initial)
    val state: StateFlow<ConnectionUiState> = mutableState.asStateFlow()

    private var savedUrl = ""
    private var dirty = false

    // Anahtar yalnız kullanıcı alana dokunduysa ve henüz yazılamadıysa gönderilir.
    private var keyDirty = false

    @Volatile
    private var writeFailed = false

    // Yeniden okumadan önceki bir yazmanın sonucu yeni alanlara uygulanmasın.
    private var generation = 0
    private var loadJob: Job? = null
    private var delayJob: Job? = null
    private var saveJob: Job? = null
    private var testJob: Job? = null

    init {
        reload()
    }

    /** Depo dışarıdan değiştiğinde (geri yükleme) alanları yeniden okur. */
    fun reload() {
        loadJob?.cancel()
        delayJob?.cancel()
        testJob?.cancel()
        dirty = false
        keyDirty = false
        writeFailed = false
        generation++
        mutableState.value = initial
        loadJob =
            viewModelScope.launch {
                try {
                    val settings = store.settings.first()
                    savedUrl = settings.apiUrl
                    mutableState.value =
                        initial.copy(
                            apiUrl = settings.apiUrl,
                            model = settings.model,
                            loaded = true,
                            hasSavedKey = settings.hasApiKey,
                        )
                } catch (error: IOException) {
                    Log.w(TAG, "Bağlantı ayarları okunamadı", error)
                    // Yüklenmiş sayılmaz: boş alanlar kayıtlı değerlerin üstüne yazılmasın.
                    mutableState.value = initial.copy(storageError = StorageError.LOAD)
                }
            }
    }

    fun onUrlChange(value: String) = edit { it.copy(apiUrl = value) }

    fun onKeyChange(value: String) =
        edit {
            if (it.keyMasked && value == KEY_MASK) {
                it
            } else {
                // Yeniden çizimden önce gelen tuş da noktaları taşır; anahtara yalnız kullanıcının karakterleri girer.
                it.copy(apiKey = value.replace(KEY_MASK.take(1), ""))
            }
        }

    fun onModelChange(value: String) = edit { it.copy(model = value) }

    private fun edit(change: (ConnectionUiState) -> ConnectionUiState) {
        val current = mutableState.value
        val next = change(current)
        if (!current.loaded || next == current) return
        testJob?.cancel()
        mutableState.value = next.copy(check = ConnectionCheck.Idle)
        dirty = true
        if (next.apiKey != current.apiKey) keyDirty = true
        delayJob?.cancel()
        delayJob =
            viewModelScope.launch {
                delay(SAVE_DELAY_MILLIS)
                flush()
            }
    }

    /** Bekleyen değişikliği hemen yazar. */
    fun flush(): Job? {
        delayJob?.cancel()
        val current = mutableState.value
        if (!dirty || !current.loaded) return saveJob
        dirty = false
        val url = if (current.urlInvalid) savedUrl else current.apiUrl.trim()
        savedUrl = url
        val key = current.apiKey?.trim()?.takeIf { keyDirty }
        val request = ConnectionSettings(url, key, current.model.trim())
        val written = generation
        saveJob = writes.submit { write(request, written) }
        return saveJob
    }

    private suspend fun write(
        settings: ConnectionSettings,
        written: Int,
    ) {
        val saved =
            try {
                store.save(settings)
                true
            } catch (error: IOException) {
                Log.w(TAG, "Bağlantı ayarları yazılamadı", error)
                false
            }
        writeFailed = !saved
        // dirty yalnız ana iş parçacığında değişir; kuyruk ana iş parçacığını beklemez.
        viewModelScope.launch {
            if (written != generation) return@launch
            if (!saved) dirty = true
            val current = mutableState.value.apiKey?.trim()
            if (saved && settings.apiKey != null && settings.apiKey == current) keyDirty = false
            mutableState.update { it.copy(storageError = if (saved) null else StorageError.SAVE) }
        }
    }

    fun test() {
        val current = mutableState.value
        if (!current.canTest) return
        mutableState.value = current.copy(check = ConnectionCheck.Running)
        testJob =
            viewModelScope.launch {
                flush()?.join()
                // Yazılamadıysa kayıtlı olan eski bağlantıdır; sonucu yeni alanlara aitmiş gibi görünmesin.
                val check = if (writeFailed) ConnectionCheck.Idle else runTest()
                ensureActive()
                mutableState.update { it.copy(check = check) }
            }
    }

    private suspend fun runTest(): ConnectionCheck =
        try {
            when (val result = tester.test()) {
                is AiResult.Success -> ConnectionCheck.Success
                is AiResult.Failure -> ConnectionCheck.Failed(result.error)
            }
        } catch (error: IOException) {
            Log.w(TAG, "Bağlantı ayarları okunamadı", error)
            mutableState.update { it.copy(storageError = StorageError.LOAD) }
            ConnectionCheck.Idle
        }

    override fun onCleared() {
        flush()
    }
}
