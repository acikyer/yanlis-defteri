package com.yanlisdefteri.app.ui.settings

import android.net.Uri
import com.yanlisdefteri.app.settings.BackupGateway
import com.yanlisdefteri.app.settings.BackupResult
import com.yanlisdefteri.app.settings.ConnectionSettings
import com.yanlisdefteri.app.settings.ConnectionStore
import com.yanlisdefteri.app.settings.ConnectionTester
import com.yanlisdefteri.data.settings.ThemeMode
import com.yanlisdefteri.app.settings.ThemePreference
import com.yanlisdefteri.core.ai.AiResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

const val TEST_URL = "https://ornek.test/v1"
const val TEST_KEY = "uydurma-anahtar"
const val TEST_MODEL = "ornek-model"

val StoredConnection = ConnectionSettings(TEST_URL, model = TEST_MODEL, hasApiKey = true)

class FakeConnectionStore(
    initial: ConnectionSettings = ConnectionSettings(),
) : ConnectionStore {
    val data = MutableStateFlow(initial)
    var key: String? = TEST_KEY.takeIf { initial.hasApiKey }
    val saves = mutableListOf<ConnectionSettings>()
    var failLoad = false
    var failSave = false
    var saveGate: CompletableDeferred<Unit>? = null
    var saveDelay: (ConnectionSettings) -> Long = { 0L }

    override val settings =
        flow {
            if (failLoad) throw IOException("okunamadı")
            emit(data.value)
        }

    override suspend fun save(settings: ConnectionSettings) {
        saveGate?.await()
        delay(saveDelay(settings))
        if (failSave) throw IOException("yazılamadı")
        saves += settings
        settings.apiKey?.let { key = it.ifEmpty { null } }
        data.value = settings.copy(apiKey = null, hasApiKey = key != null)
    }
}

class FakeConnectionTester(
    var result: AiResult<Unit> = AiResult.Success(Unit),
) : ConnectionTester {
    var tests = 0
    var failure: IOException? = null
    var gate: CompletableDeferred<Unit>? = null
    var cancelled = 0

    override suspend fun test(): AiResult<Unit> {
        tests++
        failure?.let { throw it }
        try {
            gate?.await()
        } finally {
            if (gate?.isCompleted == false) cancelled++
        }
        return result
    }
}

class FakeThemePreference(
    initial: ThemeMode = ThemeMode.SYSTEM,
) : ThemePreference {
    override val mode = MutableStateFlow(initial)
    var fail = false
    var writeDelay: (ThemeMode) -> Long = { 0L }

    override suspend fun setMode(mode: ThemeMode) {
        delay(writeDelay(mode))
        if (fail) throw IOException("yazılamadı")
        this.mode.value = mode
    }
}

class FakeBackupGateway(
    var result: BackupResult = BackupResult.Success(),
) : BackupGateway {
    override val lastBackup = MutableStateFlow<LocalDate?>(null)
    val created = mutableListOf<Uri>()
    val restored = mutableListOf<Uri>()
    var gate: CompletableDeferred<Unit>? = null
    var progress: ((Float?) -> Unit)? = null
    var cancelled = 0
    var cleanup: CompletableDeferred<Unit>? = null

    override suspend fun create(
        target: Uri,
        onProgress: (Float?) -> Unit,
    ): BackupResult {
        created += target
        return work(onProgress)
    }

    override suspend fun restore(
        source: Uri,
        onProgress: (Float?) -> Unit,
    ): BackupResult {
        restored += source
        return work(onProgress)
    }

    private suspend fun work(onProgress: (Float?) -> Unit): BackupResult {
        progress = onProgress
        try {
            gate?.await()
        } finally {
            if (gate?.isCompleted == false) cancelled++
            withContext(NonCancellable) { cleanup?.await() }
        }
        return result
    }
}
