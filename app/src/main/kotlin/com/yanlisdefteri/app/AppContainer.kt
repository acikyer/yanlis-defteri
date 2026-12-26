package com.yanlisdefteri.app

import android.content.Context
import androidx.datastore.preferences.preferencesDataStoreFile
import com.yanlisdefteri.app.settings.DataStoreThemePreference
import com.yanlisdefteri.app.settings.ThemePreference
import com.yanlisdefteri.app.settings.themeDataStore
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.imaging.ImagingEngine
import com.yanlisdefteri.imaging.OpenCvImagingEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.opencv.android.OpenCVLoader
import java.time.Clock

/** Elle bağımlılık kurulumu; uygulama ömrü boyunca tek örnek. */
class AppContainer(
    context: Context,
    val clock: Clock = Clock.systemDefaultZone(),
) {
    val appContext: Context = context.applicationContext

    val themePreference: ThemePreference by lazy {
        DataStoreThemePreference(
            themeDataStore(CoroutineScope(SupervisorJob() + Dispatchers.IO)) {
                appContext.preferencesDataStoreFile("theme")
            },
        )
    }

    val data: DataContainer by lazy { DataContainer.create(appContext, clock) }

    val imaging: ImagingEngine by lazy {
        OpenCvImagingEngine { check(OpenCVLoader.initLocal()) { "OpenCV yüklenemedi" } }
    }
}
