package com.yanlisdefteri.app

import android.content.Context
import android.content.pm.ApplicationInfo
import com.yanlisdefteri.app.capture.DataPhotoQueue
import com.yanlisdefteri.app.capture.ImportPhotoIntake
import com.yanlisdefteri.app.processing.ProcessingContainer
import com.yanlisdefteri.app.report.DataWeeklyReportSource
import com.yanlisdefteri.app.report.PdfReportExporter
import com.yanlisdefteri.app.review.syncReviewReminder
import com.yanlisdefteri.app.scan.ScannedQuestions
import com.yanlisdefteri.app.scan.scanDependencies
import com.yanlisdefteri.app.settings.DataBackupGateway
import com.yanlisdefteri.app.settings.DataConnectionStore
import com.yanlisdefteri.app.settings.DataThemePreference
import com.yanlisdefteri.app.settings.ThemePreference
import com.yanlisdefteri.app.settings.VisionConnectionTester
import com.yanlisdefteri.app.ui.navigation.CaptureDependencies
import com.yanlisdefteri.app.ui.navigation.CorrectionDependencies
import com.yanlisdefteri.app.ui.navigation.captureDependencies
import com.yanlisdefteri.app.ui.navigation.correctionDependencies
import com.yanlisdefteri.app.ui.paper.PaperDependencies
import com.yanlisdefteri.app.ui.paper.paperDependencies
import com.yanlisdefteri.app.ui.report.ReportDependencies
import com.yanlisdefteri.app.ui.settings.SettingsDependencies
import com.yanlisdefteri.app.ui.todayFlow
import com.yanlisdefteri.app.widget.DataWidgetSummarySource
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.imaging.ImagingEngine
import com.yanlisdefteri.imaging.OpenCvImagingEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import org.opencv.android.OpenCVLoader
import java.time.Clock
import java.time.LocalDate

/** Elle bağımlılık kurulumu; uygulama ömrü boyunca tek örnek. */
class AppContainer(
    context: Context,
    val clock: Clock = SystemZoneClock(),
) {
    val appContext: Context = context.applicationContext

    val data: DataContainer by lazy { DataContainer.create(appContext, clock) }

    val imaging: ImagingEngine by lazy {
        OpenCvImagingEngine { check(OpenCVLoader.initLocal()) { "OpenCV yüklenemedi" } }
    }

    val curriculum: Flow<Curriculum> by lazy { CurriculumSource(data.settings.settings, data.files::file).curriculum }

    val imaging: ImagingEngine by lazy {
        OpenCvImagingEngine { check(OpenCVLoader.initLocal()) { "OpenCV yüklenemedi" } }
    }

    val processing by lazy {
        val debuggable = appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        ProcessingContainer(appContext, data, { imaging }, curriculum, debuggable)
    }

    /** İlk erişim ana iş parçacığından olmalı: çekim bekleme alanı oradan çağrılır. */
    val capture: CaptureDependencies by lazy {
        captureDependencies(
            context = appContext,
            intake = ImportPhotoIntake({ processing.importService }),
            queue = DataPhotoQueue(data) { processing.importService.retry(it) },
            appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            clock = clock,
        )
    }

    val correction: CorrectionDependencies by lazy { correctionDependencies(this) }

    val themePreference: ThemePreference by lazy { DataThemePreference(data.settings) }

    val widgetSummarySource: DataWidgetSummarySource by lazy {
        DataWidgetSummarySource(data.questions, data.reviews, data.settings)
    }

    val reportDependencies: ReportDependencies by lazy {
        val source =
            DataWeeklyReportSource(
                data.questions,
                data.reviews,
                curriculum,
                todayFlow(clock),
                appContext.getString(R.string.report_unknown_topic),
            )
        ReportDependencies(source, PdfReportExporter(appContext), today = { LocalDate.now(clock) })
    }

    val settingsDependencies: SettingsDependencies by lazy {
        val application = appContext as YanlisDefteriApplication
        val debuggable = appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        val backup =
            DataBackupGateway(appContext, data.backup, data.settings, processing.gate, clock, afterRestore = {
                syncReviewReminder(application, application)
            })
        SettingsDependencies(
            connectionStore = DataConnectionStore(data.settings) { processing.scheduler.startLabeling() },
            connectionTester = VisionConnectionTester(data.settings, debuggable),
            themePreference = themePreference,
            backupGateway = backup,
            saveScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            clock = clock,
            localHttpAllowed = debuggable,
        )
    }

    val paper: PaperDependencies by lazy { paperDependencies(data, appContext, clock, curriculum) }

    val scannedQuestions: ScannedQuestions by lazy { scanDependencies(data, clock, curriculum) }
}
