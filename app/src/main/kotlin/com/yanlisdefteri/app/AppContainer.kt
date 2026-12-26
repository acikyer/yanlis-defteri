package com.yanlisdefteri.app

import android.content.Context
import androidx.datastore.preferences.preferencesDataStoreFile
import com.yanlisdefteri.app.report.DataWeeklyReportSource
import com.yanlisdefteri.app.report.PdfReportExporter
import com.yanlisdefteri.app.report.activeCurriculum
import com.yanlisdefteri.app.settings.DataStoreThemePreference
import com.yanlisdefteri.app.settings.ThemePreference
import com.yanlisdefteri.app.settings.themeDataStore
import com.yanlisdefteri.app.time.SystemZoneClock
import com.yanlisdefteri.app.time.currentDays
import com.yanlisdefteri.app.ui.report.ReportDependencies
import com.yanlisdefteri.app.widget.DataWidgetSummarySource
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.imaging.ImagingEngine
import com.yanlisdefteri.imaging.OpenCvImagingEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.opencv.android.OpenCVLoader
import java.time.Clock
import java.time.LocalDate

/** Elle bağımlılık kurulumu; uygulama ömrü boyunca tek örnek. */
class AppContainer(
    context: Context,
    val clock: Clock = SystemZoneClock(),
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

    val widgetSummarySource: DataWidgetSummarySource by lazy {
        DataWidgetSummarySource(data.questions, data.reviews, data.settings)
    }

    val reportDependencies: ReportDependencies by lazy {
        val source =
            DataWeeklyReportSource(
                data.questions,
                data.reviews,
                activeCurriculum(data.settings, data.files),
                currentDays(clock),
                appContext.getString(R.string.report_unknown_topic),
            )
        ReportDependencies(source, PdfReportExporter(appContext), today = { LocalDate.now(clock) })
    }
}
