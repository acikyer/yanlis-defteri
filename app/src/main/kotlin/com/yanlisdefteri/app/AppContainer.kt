package com.yanlisdefteri.app

import android.content.Context
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.imaging.ImagingEngine
import com.yanlisdefteri.imaging.OpenCvImagingEngine
import org.opencv.android.OpenCVLoader
import java.time.Clock

/** Elle bağımlılık kurulumu; uygulama ömrü boyunca tek örnek. */
class AppContainer(
    context: Context,
    val clock: Clock = Clock.systemDefaultZone(),
) {
    val appContext: Context = context.applicationContext

    val data: DataContainer by lazy { DataContainer.create(appContext, clock) }

    val imaging: ImagingEngine by lazy {
        OpenCvImagingEngine { check(OpenCVLoader.initLocal()) { "OpenCV yüklenemedi" } }
    }
}
