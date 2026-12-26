package com.yanlisdefteri.app

import android.app.Application
import com.yanlisdefteri.app.settings.clearBackupLeftovers
import com.yanlisdefteri.app.time.currentDays
import com.yanlisdefteri.app.widget.WidgetSummaryOwner
import com.yanlisdefteri.app.widget.WidgetSummarySource
import com.yanlisdefteri.app.widget.refreshWidgetsOnChange
import com.yanlisdefteri.app.widget.retryWithBackoff
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Clock

class YanlisDefteriApplication :
    Application(),
    WidgetSummaryOwner {
    val container: AppContainer by lazy { AppContainer(this) }

    override val widgetSummarySource: WidgetSummarySource get() = container.widgetSummarySource

    override val clock: Clock get() = container.clock

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        scope.launch { clearBackupLeftovers(this@YanlisDefteriApplication) }
        scope.launch {
            val changes = container.widgetSummarySource.changes(currentDays(clock)).retryWithBackoff()
            refreshWidgetsOnChange(this@YanlisDefteriApplication, changes)
        }
    }
}
