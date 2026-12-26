package com.yanlisdefteri.app

import android.content.Context
import com.yanlisdefteri.app.scan.ScannedQuestions
import com.yanlisdefteri.app.scan.scanDependencies
import com.yanlisdefteri.app.ui.paper.PaperDependencies
import com.yanlisdefteri.app.ui.paper.paperDependencies
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.imaging.ImagingEngine
import com.yanlisdefteri.imaging.OpenCvImagingEngine
import kotlinx.coroutines.flow.Flow
import org.opencv.android.OpenCVLoader
import java.time.Clock

/** Elle bağımlılık kurulumu; uygulama ömrü boyunca tek örnek. */
class AppContainer(
    context: Context,
    val clock: Clock = Clock.systemDefaultZone(),
) {
    val appContext: Context = context.applicationContext

    val data: DataContainer by lazy { DataContainer.create(appContext, clock) }

    val curriculum: Flow<Curriculum> by lazy { CurriculumSource(data.settings.settings, data.files::file).curriculum }

    val paper: PaperDependencies by lazy { paperDependencies(data, appContext, clock, curriculum) }

    val scannedQuestions: ScannedQuestions by lazy { scanDependencies(data, clock, curriculum) }

    val imaging: ImagingEngine by lazy {
        OpenCvImagingEngine { check(OpenCVLoader.initLocal()) { "OpenCV yüklenemedi" } }
    }
}
