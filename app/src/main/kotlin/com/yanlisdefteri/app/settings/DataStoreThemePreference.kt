package com.yanlisdefteri.app.settings

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.File
import java.io.IOException

private const val TAG = "ThemePreference"
private val THEME_KEY = stringPreferencesKey("theme_mode")

class DataStoreThemePreference(
    private val store: DataStore<Preferences>,
) : ThemePreference {
    override val mode: Flow<ThemeMode> =
        store.data
            .catch { error ->
                if (error !is IOException) throw error
                // Tema okunamaması uygulamanın açılmasını engellememeli.
                Log.w(TAG, "Tema tercihi okunamadı", error)
                emit(emptyPreferences())
            }.map { preferences -> ThemeMode.entries.find { it.name == preferences[THEME_KEY] } ?: ThemeMode.SYSTEM }

    override suspend fun setMode(mode: ThemeMode) {
        store.edit { it[THEME_KEY] = mode.name }
    }
}

/** Bozuk dosya silinip varsayılana dönülür. */
fun themeDataStore(
    scope: CoroutineScope,
    produceFile: () -> File,
): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
        corruptionHandler =
            ReplaceFileCorruptionHandler { error ->
                Log.w(TAG, "Tema dosyası bozuk, varsayılana dönüldü", error)
                emptyPreferences()
            },
        scope = scope,
        produceFile = produceFile,
    )
