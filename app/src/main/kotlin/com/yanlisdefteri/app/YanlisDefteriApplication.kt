package com.yanlisdefteri.app

import android.app.Application
import android.util.Log
import androidx.work.Configuration
import androidx.work.DelegatingWorkerFactory
import com.yanlisdefteri.app.processing.work.ProcessingWorkerFactory
import com.yanlisdefteri.app.review.DataReviewGateway
import com.yanlisdefteri.app.review.DataReviewSettingsGateway
import com.yanlisdefteri.app.review.ReviewGateway
import com.yanlisdefteri.app.review.ReviewSettingsGateway
import com.yanlisdefteri.app.review.reminder.ReviewDependencies
import com.yanlisdefteri.app.settings.clearBackupLeftovers
import com.yanlisdefteri.app.ui.todayFlow
import com.yanlisdefteri.app.widget.WidgetSummaryOwner
import com.yanlisdefteri.app.widget.WidgetSummarySource
import com.yanlisdefteri.app.widget.hasReviewWidgets
import com.yanlisdefteri.app.widget.refreshWidgetsOnChange
import com.yanlisdefteri.app.widget.retryWithBackoff
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Clock

private const val TAG = "YanlisDefteri"

class YanlisDefteriApplication :
    Application(),
    Configuration.Provider,
    ReviewDependencies,
    WidgetSummaryOwner {
    val container: AppContainer by lazy { AppContainer(this) }

    override val clock: Clock get() = container.clock

    override val reviewGateway: ReviewGateway by lazy {
        DataReviewGateway(container.data, container.curriculum, container.clock, getString(R.string.review_no_topic))
    }

    override val reviewSettingsGateway: ReviewSettingsGateway by lazy { DataReviewSettingsGateway(container.data.settings) }

    private val workerFactory = DelegatingWorkerFactory()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Açılışta yarım kalan işleri kuran görev. */
    lateinit var startup: Job
        private set

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        workerFactory.addFactory(ProcessingWorkerFactory(lazy { container.processing.workerDependencies }))
        scope.launch { clearBackupLeftovers(this@YanlisDefteriApplication) }
        followWidgetChanges()
        startup = scope.launch { resumeProcessing() }
    }

    // Açılışta kurulamayan iş uygulamayı düşürmemeli; bir sonraki alımda yine kurulur.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun resumeProcessing() {
        try {
            container.processing.scheduler.resume()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Bekleyen işler başlatılamadı", e)
        }
    }

    override val widgetSummarySource: WidgetSummarySource get() = container.widgetSummarySource

    private var widgetRefresh: Job? = null

    // Widget yokken veritabanı yalnız izlemek için açılmaz.
    override fun followWidgetChanges() {
        if (widgetRefresh != null || !hasReviewWidgets(this)) return
        widgetRefresh =
            scope.launch {
                val changes = container.widgetSummarySource.changes(todayFlow(clock)).retryWithBackoff()
                refreshWidgetsOnChange(this@YanlisDefteriApplication, changes)
            }
    }
}
