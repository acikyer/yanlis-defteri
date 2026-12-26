package com.yanlisdefteri.app.review

import com.yanlisdefteri.data.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.LocalTime

private const val MINUTES_PER_HOUR = 60

class DataReviewSettingsGateway(
    private val repository: SettingsRepository,
) : ReviewSettingsGateway {
    // Ayar okuma Keystore'da anahtar çözer.
    override val settings: Flow<ReviewSettings> =
        repository.settings
            .map {
                val preferences = it.preferences
                ReviewSettings(
                    dailyGoal = preferences.dailyGoal,
                    reminderEnabled = preferences.reminderEnabled,
                    reminderTime = LocalTime.of(0, 0).plusMinutes(preferences.reminderMinutes.toLong()),
                )
            }.distinctUntilChanged()
            .flowOn(Dispatchers.IO)

    override suspend fun save(settings: ReviewSettings) =
        repository.updatePreferences {
            it.copy(
                dailyGoal = settings.dailyGoal,
                reminderEnabled = settings.reminderEnabled,
                reminderMinutes = settings.reminderTime.hour * MINUTES_PER_HOUR + settings.reminderTime.minute,
            )
        }
}
