package com.yanlisdefteri.app.ui.settings

import android.net.Uri
import com.yanlisdefteri.app.settings.BackupGateway
import com.yanlisdefteri.app.settings.BackupResult
import com.yanlisdefteri.app.settings.ConnectionSettings
import com.yanlisdefteri.app.settings.ConnectionStore
import com.yanlisdefteri.app.settings.ConnectionTestResult
import com.yanlisdefteri.app.settings.ConnectionTester
import com.yanlisdefteri.app.settings.ThemeMode
import com.yanlisdefteri.app.settings.ThemePreference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import java.io.IOException
import java.time.LocalDate

const val TEST_URL = "https://ornek.test/v1"
const val TEST_KEY = "uydurma-anahtar"
const val TEST_MODEL = "ornek-model"

class FakeConnectionStore(
    initial: ConnectionSettings = ConnectionSettings(),
) : ConnectionStore {
    val data = MutableStateFlow(initial)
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
        data.value = settings
    }
}

class FakeConnectionTester(
    var result: ConnectionTestResult = ConnectionTestResult.Success,
) : ConnectionTester {
    val tested = mutableListOf<ConnectionSettings>()
    var gate: CompletableDeferred<Unit>? = null
    var cancelled = 0

    override suspend fun test(settings: ConnectionSettings): ConnectionTestResult {
        tested += settings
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
    var result: BackupResult = BackupResult.Success,
) : BackupGateway {
    override val lastBackup = MutableStateFlow<LocalDate?>(null)
    val created = mutableListOf<Uri>()
    val restored = mutableListOf<Uri>()
    var gate: CompletableDeferred<Unit>? = null
    var progress: ((Float) -> Unit)? = null
    var cancelled = 0
    var cleanup: CompletableDeferred<Unit>? = null

    override suspend fun create(
        target: Uri,
        onProgress: (Float) -> Unit,
    ): BackupResult {
        created += target
        return work(onProgress)
    }

    override suspend fun restore(
        source: Uri,
        onProgress: (Float) -> Unit,
    ): BackupResult {
        restored += source
        return work(onProgress)
    }

    private suspend fun work(onProgress: (Float) -> Unit): BackupResult {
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
