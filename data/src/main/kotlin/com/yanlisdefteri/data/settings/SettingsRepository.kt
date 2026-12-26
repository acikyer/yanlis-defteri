package com.yanlisdefteri.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.yanlisdefteri.core.ai.AiSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun updatePreferences(change: (UserPreferences) -> UserPreferences)

    suspend fun setConnection(
        apiUrl: String,
        model: String,
    )

    /** Boş metin anahtarı siler. */
    suspend fun setApiKey(apiKey: String)

    /** Adres ya da model girilmemişse null. */
    suspend fun aiSettings(): AiSettings?

    suspend fun markBackedUp(at: Long)
}

/** Yedeğe giren kısım: adres ve anahtar yoktur. */
internal data class ArchivedSettings(
    val model: String,
    val preferences: UserPreferences,
)

internal class DataStoreSettingsRepository(
    private val store: DataStore<Preferences>,
    private val cipher: KeyCipher,
) : SettingsRepository {
    // Anahtar çözme Keystore'a gider; ana iş parçacığında yapılmaz.
    override val settings: Flow<AppSettings> = store.data.map(::read).flowOn(Dispatchers.IO)

    override suspend fun updatePreferences(change: (UserPreferences) -> UserPreferences) {
        store.edit { it[PREFERENCES] = json.encodeToString(change(preferences(it))) }
    }

    override suspend fun setConnection(
        apiUrl: String,
        model: String,
    ) {
        store.edit {
            it[API_URL] = apiUrl.trim()
            it[MODEL] = model.trim()
        }
    }

    override suspend fun setApiKey(apiKey: String) {
        val trimmed = apiKey.trim()
        val encrypted = withContext(Dispatchers.IO) { trimmed.takeIf { it.isNotEmpty() }?.let(cipher::encrypt) }
        store.edit {
            if (encrypted == null) it.remove(API_KEY) else it[API_KEY] = encrypted
        }
    }

    override suspend fun aiSettings(): AiSettings? {
        val values = store.data.first()
        val url = values[API_URL].orEmpty()
        val model = values[MODEL].orEmpty()
        if (url.isEmpty() || model.isEmpty()) return null
        val key = withContext(Dispatchers.IO) { apiKey(values) }
        return AiSettings(url, key.orEmpty(), model)
    }

    override suspend fun markBackedUp(at: Long) {
        store.edit { it[LAST_BACKUP] = at }
    }

    suspend fun archived(): ArchivedSettings {
        val values = store.data.first()
        return ArchivedSettings(values[MODEL].orEmpty(), preferences(values))
    }

    suspend fun restore(archived: ArchivedSettings) {
        store.edit {
            it[MODEL] = archived.model
            it[PREFERENCES] = json.encodeToString(archived.preferences)
        }
    }

    private fun read(values: Preferences) =
        AppSettings(
            apiUrl = values[API_URL].orEmpty(),
            model = values[MODEL].orEmpty(),
            hasApiKey = apiKey(values) != null,
            lastBackupAt = values[LAST_BACKUP],
            preferences = preferences(values),
        )

    private fun apiKey(values: Preferences): String? = values[API_KEY]?.let(cipher::decrypt)

    private fun preferences(values: Preferences): UserPreferences =
        values[PREFERENCES]?.let { json.decodeFromString<UserPreferences>(it) } ?: UserPreferences()

    private companion object {
        val API_URL = stringPreferencesKey("api_url")
        val MODEL = stringPreferencesKey("model")
        val API_KEY = stringPreferencesKey("api_key")
        val PREFERENCES = stringPreferencesKey("preferences")
        val LAST_BACKUP = longPreferencesKey("last_backup_at")
        val json = Json { ignoreUnknownKeys = true }
    }
}
