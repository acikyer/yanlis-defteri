package com.yanlisdefteri.app.settings

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.integration.FakeAndroidKeyStore
import com.yanlisdefteri.app.integration.MovableClock
import com.yanlisdefteri.app.integration.testData
import com.yanlisdefteri.data.settings.SettingsRepository
import com.yanlisdefteri.data.settings.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class ThemePreferenceTest {
    @get:Rule
    val keyStore = FakeAndroidKeyStore()

    private val data = testData(ApplicationProvider.getApplicationContext<Application>(), MovableClock())
    private val preference = DataThemePreference(data.settings)

    @Test
    fun choiceIsKeptInTheSettingsThatGoIntoTheBackup() =
        runBlocking {
            assertEquals(ThemeMode.SYSTEM, preference.mode.first())

            preference.setMode(ThemeMode.DARK)

            assertEquals(ThemeMode.DARK, preference.mode.first())
            assertEquals(
                ThemeMode.DARK,
                data.settings.settings
                    .first()
                    .preferences.themeMode,
            )
        }

    @Test
    fun unreadableSettingsFallBackToTheSystemTheme() =
        runBlocking {
            val broken =
                object : SettingsRepository by data.settings {
                    override val settings = flow<Nothing> { throw IOException("okunamadı") }
                }

            assertEquals(ThemeMode.SYSTEM, DataThemePreference(broken).mode.first())
        }
}
