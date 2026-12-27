package com.yanlisdefteri.app

import android.app.Application
import com.yanlisdefteri.app.review.DataReviewGateway
import com.yanlisdefteri.app.review.DataReviewSettingsGateway
import com.yanlisdefteri.app.review.ReviewGateway
import com.yanlisdefteri.app.review.ReviewSettingsGateway
import com.yanlisdefteri.app.review.reminder.ReviewDependencies
import com.yanlisdefteri.app.settings.clearBackupLeftovers
import com.yanlisdefteri.app.ui.todayFlow
import com.yanlisdefteri.app.widget.WidgetFollower
import com.yanlisdefteri.app.widget.WidgetSummaryOwner
import com.yanlisdefteri.app.widget.WidgetSummarySource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.Clock

class YanlisDefteriApplication :
    Application(),
    ReviewDependencies,
    WidgetSummaryOwner {
    val container: AppContainer by lazy { AppContainer(this) }

    override val clock: Clock get() = container.clock

    override val reviewGateway: ReviewGateway by lazy {
        DataReviewGateway(container.data, container.curriculum, container.clock, getString(R.string.review_no_topic))
    }

    override val reviewSettingsGateway: ReviewSettingsGateway by lazy { DataReviewSettingsGateway(container.data.settings) }

    override val widgetSummarySource: WidgetSummarySource get() = container.widgetSummarySource

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val widgetFollower by lazy {
        WidgetFollower(this, scope) { container.widgetSummarySource.changes(todayFlow(clock)) }
    }

    override fun onCreate() {
        super.onCreate()
        scope.launch { clearBackupLeftovers(this@YanlisDefteriApplication) }
        followWidgetChanges()
    }

    override fun followWidgetChanges() = widgetFollower.follow()

    // Yalnız testte çağrılır: izleme sonraki teste hata taşımasın.
    override fun onTerminate() {
        scope.cancel()
        super.onTerminate()
    }
}
