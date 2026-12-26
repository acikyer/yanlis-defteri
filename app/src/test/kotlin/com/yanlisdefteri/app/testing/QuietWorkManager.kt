package com.yanlisdefteri.app.testing

import android.app.Application
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper

/** İşler sıraya girer ama çalışmaz; testte OpenCV yüklenmez. */
fun initQuietWorkManager(application: Application) {
    val configuration = Configuration.Builder().setExecutor { }.build()
    WorkManagerTestInitHelper.initializeTestWorkManager(application, configuration)
}
