package com.yanlisdefteri.app.ui.settings

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.settings.ConnectionSettings
import com.yanlisdefteri.app.settings.ConnectionStore
import com.yanlisdefteri.app.settings.ConnectionTestResult
import com.yanlisdefteri.app.settings.ConnectionTester
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

internal const val SAVE_DELAY_MILLIS = 600L
private const val TAG = "ConnectionSettings"

/** [saveScope] ekrandan uzun yaşar; böylece son yazma ekran kapanınca yarıda kalmaz. */
class ConnectionViewModel(
    private val store: ConnectionStore,
    private val tester: ConnectionTester,
    private val saveScope: CoroutineScope,
) : ViewModel() {
    private val mutableState = MutableStateFlow(ConnectionUiState())
    val state: StateFlow<ConnectionUiState> = mutableState.asStateFlow()

    private val writeLock = Mutex()
    private var savedUrl = ""
    private var dirty = false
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
        mutableState.value = ConnectionUiState()
        loadJob =
            viewModelScope.launch {
                try {
                    val settings = store.settings.first()
                    savedUrl = settings.apiUrl
                    mutableState.value =
                        ConnectionUiState(settings.apiUrl, settings.apiKey, settings.model, loaded = true)
                } catch (error: IOException) {
                    Log.w(TAG, "Bağlantı ayarları okunamadı", error)
                    savedUrl = ""
                    mutableState.value = ConnectionUiState(loaded = true, storageError = StorageError.LOAD)
                }
            }
    }

    fun onUrlChange(value: String) = edit { it.copy(apiUrl = value) }

    fun onKeyChange(value: String) = edit { it.copy(apiKey = value) }

    fun onModelChange(value: String) = edit { it.copy(model = value) }

    private fun edit(change: (ConnectionUiState) -> ConnectionUiState) {
        val current = mutableState.value
        val next = change(current)
        if (!current.loaded || next == current) return
        testJob?.cancel()
        mutableState.value = next.copy(check = ConnectionCheck.Idle)
        dirty = true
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
        if (!dirty) return saveJob
        dirty = false
        val current = mutableState.value
        val typed = current.settings()
        val url = if (current.urlInvalid) savedUrl else typed.apiUrl
        savedUrl = url
        saveJob = saveScope.launch { write(typed.copy(apiUrl = url)) }
        return saveJob
    }

    private suspend fun write(settings: ConnectionSettings) {
        writeLock.withLock {
            try {
                store.save(settings)
                mutableState.update { it.copy(storageError = null) }
            } catch (error: IOException) {
                Log.w(TAG, "Bağlantı ayarları yazılamadı", error)
                dirty = true
                mutableState.update { it.copy(storageError = StorageError.SAVE) }
            }
        }
    }

    fun test() {
        val current = mutableState.value
        if (!current.canTest) return
        mutableState.value = current.copy(check = ConnectionCheck.Running)
        testJob =
            viewModelScope.launch {
                flush()?.join()
                val result = tester.test(current.settings())
                ensureActive()
                val check =
                    when (result) {
                        ConnectionTestResult.Success -> ConnectionCheck.Success
                        is ConnectionTestResult.Failure -> ConnectionCheck.Failed(result.error)
                    }
                mutableState.update { it.copy(check = check) }
            }
    }

    override fun onCleared() {
        flush()
    }
}
