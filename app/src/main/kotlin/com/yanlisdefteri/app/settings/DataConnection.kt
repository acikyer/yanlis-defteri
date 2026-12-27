package com.yanlisdefteri.app.settings

import android.util.Log
import com.yanlisdefteri.core.ai.AiError
import com.yanlisdefteri.core.ai.AiResult
import com.yanlisdefteri.core.ai.VisionAi
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.data.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.ProviderException

private const val TAG = "ConnectionStore"

class DataConnectionStore(
    private val repository: SettingsRepository,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val onConnectionChanged: suspend () -> Unit = {},
) : ConnectionStore {
    override val settings: Flow<ConnectionSettings> =
        repository.settings
            .map { ConnectionSettings(it.apiUrl, model = it.model, hasApiKey = it.hasApiKey) }
            .catch { throw asStorageError(it) }
            .flowOn(dispatcher)

    override suspend fun save(settings: ConnectionSettings) {
        val changed =
            try {
                write(settings)
            } catch (error: SerializationException) {
                throw asStorageError(error)
            } catch (error: GeneralSecurityException) {
                throw asStorageError(error)
            } catch (error: ProviderException) {
                throw asStorageError(error)
            }
        if (changed) announceChange()
    }

    /** Kayıtlı adres, model ya da anahtar farklılaştıysa true. */
    private suspend fun write(settings: ConnectionSettings): Boolean {
        val before = repository.settings.first()
        val key = settings.apiKey
        val newAddress = before.apiUrl != settings.apiUrl.trim()
        val changed =
            newAddress ||
                before.model != settings.model.trim() ||
                (key != null && isNewKey(key.trim(), before.hasApiKey))
        // Arada hata olursa eski anahtar yeni adrese gitmesin.
        if (key != null && newAddress) repository.setApiKey("")
        repository.setConnection(settings.apiUrl, settings.model)
        key?.let { repository.setApiKey(it) }
        return changed
    }

    // Adres ya da model boşken kayıtlı anahtar okunamaz; değişmiş sayılır.
    private suspend fun isNewKey(
        key: String,
        hadKey: Boolean,
    ): Boolean = key != if (hadKey) repository.aiSettings()?.apiKey else ""

    // Ayar yazıldı; başlatılamayan işi sonraki açılış kurar. İletide adres olabileceği için yalnız tür yazılır.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun announceChange() {
        try {
            onConnectionChanged()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Etiketleme başlatılamadı: ${e.javaClass.simpleName}")
        }
    }
}

// Bozuk ayar dosyası ve Keystore arızası da çağıran için depo hatasıdır.
private fun asStorageError(error: Throwable): Throwable =
    when (error) {
        is SerializationException, is GeneralSecurityException, is ProviderException -> {
            IOException("Bağlantı ayarları kullanılamadı", error)
        }

        else -> {
            error
        }
    }

class VisionConnectionTester(
    private val repository: SettingsRepository,
    private val allowInsecureLocalhost: Boolean = false,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ConnectionTester {
    override suspend fun test(): AiResult<Unit> =
        withContext(dispatcher) {
            val settings =
                try {
                    repository.aiSettings()
                } catch (error: SerializationException) {
                    throw asStorageError(error)
                } catch (error: ProviderException) {
                    throw asStorageError(error)
                }
            if (settings == null) {
                AiResult.Failure(AiError.InvalidSettings)
            } else {
                VisionAi(settings, CurriculumParser.bundled(), allowInsecureLocalhost).testConnection()
            }
        }
}
