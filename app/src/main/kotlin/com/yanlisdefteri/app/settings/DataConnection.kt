package com.yanlisdefteri.app.settings

import com.yanlisdefteri.core.ai.AiError
import com.yanlisdefteri.core.ai.AiResult
import com.yanlisdefteri.core.ai.VisionAi
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.data.settings.SettingsRepository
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

class DataConnectionStore(
    private val repository: SettingsRepository,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ConnectionStore {
    override val settings: Flow<ConnectionSettings> =
        repository.settings
            .map { ConnectionSettings(it.apiUrl, model = it.model, hasApiKey = it.hasApiKey) }
            .catch { throw asStorageError(it) }
            .flowOn(dispatcher)

    override suspend fun save(settings: ConnectionSettings) {
        try {
            val key = settings.apiKey
            // Arada hata olursa eski anahtar yeni adrese gitmesin.
            if (key != null && repository.settings.first().apiUrl != settings.apiUrl.trim()) repository.setApiKey("")
            repository.setConnection(settings.apiUrl, settings.model)
            key?.let { repository.setApiKey(it) }
        } catch (error: SerializationException) {
            throw asStorageError(error)
        } catch (error: GeneralSecurityException) {
            throw asStorageError(error)
        } catch (error: ProviderException) {
            throw asStorageError(error)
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
