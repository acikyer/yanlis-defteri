package com.yanlisdefteri.app.settings

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ThemePreferenceTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file: File by lazy { File(folder.root, "theme.preferences_pb") }

    // Aynı dosya için aynı anda tek DataStore olabilir.
    private fun <T> withStore(block: suspend (DataStoreThemePreference, suspend (String) -> Unit) -> T): T =
        runBlocking {
            val job = Job()
            val store = themeDataStore(CoroutineScope(Dispatchers.IO + job)) { file }
            val result =
                block(DataStoreThemePreference(store)) { raw -> store.edit { it[stringPreferencesKey("theme_mode")] = raw } }
            job.cancelAndJoin()
            result
        }

    @Test
    fun defaultsToSystemAndRemembersChoice() {
        withStore { preference, _ ->
            assertEquals(ThemeMode.SYSTEM, preference.mode.first())
            preference.setMode(ThemeMode.DARK)
        }
        withStore { preference, _ -> assertEquals(ThemeMode.DARK, preference.mode.first()) }
    }

    @Test
    fun corruptFileFallsBackToDefaultAndAcceptsNewChoice() {
        file.writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6, 7))

        withStore { preference, _ ->
            assertEquals(ThemeMode.SYSTEM, preference.mode.first())
            preference.setMode(ThemeMode.LIGHT)
            assertEquals(ThemeMode.LIGHT, preference.mode.first())
        }
    }

    @Test
    fun unknownStoredValueFallsBackToDefault() {
        withStore { preference, writeRaw ->
            writeRaw("MOR")
            assertEquals(ThemeMode.SYSTEM, preference.mode.first())
        }
    }
}
