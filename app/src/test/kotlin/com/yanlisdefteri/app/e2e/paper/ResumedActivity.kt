package com.yanlisdefteri.app.e2e.paper

import androidx.activity.ComponentActivity
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage

internal fun resumedActivity(): ComponentActivity {
    var found: ComponentActivity? = null
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
        found =
            ActivityLifecycleMonitorRegistry
                .getInstance()
                .getActivitiesInStage(Stage.RESUMED)
                .single() as ComponentActivity
    }
    return checkNotNull(found)
}
