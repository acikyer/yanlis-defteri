package com.yanlisdefteri.app

import android.app.Application
import android.util.Log
import com.yanlisdefteri.app.settings.clearBackupLeftovers
import com.yanlisdefteri.app.time.currentDays
import com.yanlisdefteri.app.widget.WidgetSummaryOwner
import com.yanlisdefteri.app.widget.WidgetSummarySource
import com.yanlisdefteri.app.widget.refreshWidgetsOnChange
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class YanlisDefteriApplication :
    Application(),
    WidgetSummaryOwner {
    val container: AppContainer by lazy { AppContainer(this) }

    override val widgetSummarySource: WidgetSummarySource get() = container.widgetSummarySource

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        clearBackupLeftovers(this)
        scope.launch {
            val changes =
                container.widgetSummarySource
                    .changes(currentDays(container.clock))
                    .catch { error -> Log.e("ReviewWidget", "Widget değişiklikleri izlenemedi", error) }
            refreshWidgetsOnChange(this@YanlisDefteriApplication, changes)
        }
    }
}
