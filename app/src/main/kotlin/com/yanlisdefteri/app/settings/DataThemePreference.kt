package com.yanlisdefteri.app.settings

import android.util.Log
import com.yanlisdefteri.data.settings.SettingsRepository
import com.yanlisdefteri.data.settings.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import java.io.IOException

private const val TAG = "ThemePreference"

/** Tema, yedeğe giren kullanıcı ayarlarında tutulur; geri yükleme onu da getirir. */
class DataThemePreference(
    private val repository: SettingsRepository,
) : ThemePreference {
    override val mode: Flow<ThemeMode> =
        repository.settings
            .map { it.preferences.themeMode }
            .distinctUntilChanged()
            .catch { error ->
                if (error !is IOException && error !is SerializationException) throw error
                // Tema okunamaması uygulamanın açılmasını engellememeli.
                Log.w(TAG, "Tema tercihi okunamadı", error)
                emit(ThemeMode.SYSTEM)
            }

    override suspend fun setMode(mode: ThemeMode) {
        try {
            repository.updatePreferences { it.copy(themeMode = mode) }
        } catch (error: SerializationException) {
            throw IOException("Tema tercihi yazılamadı", error)
        }
    }
}
