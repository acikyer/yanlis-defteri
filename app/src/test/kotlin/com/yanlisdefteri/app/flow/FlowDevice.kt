package com.yanlisdefteri.app.flow

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.yanlisdefteri.app.YanlisDefteriApplication
import org.robolectric.Shadows.shadowOf
import java.io.File

/** Robolectric tarafı: gerçek işçileri koşturan test WorkManager'ı. */
internal object FlowDevice {
    private var shared = 0

    fun prepare(application: YanlisDefteriApplication) {
        val configuration =
            Configuration
                .Builder()
                .setExecutor(SynchronousExecutor())
                .setWorkerFactory(application.workManagerConfiguration.workerFactory)
                .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(application, configuration)
    }

    fun share(
        application: YanlisDefteriApplication,
        file: File,
    ): Uri {
        // Robolectric BitmapFactory ilk kez arka planda kullanılırsa süreç düşüyor.
        BitmapFactory.decodeFile(file.path)
        val uri = Uri.parse("content://akis.testi/foto/${shared++}")
        val bytes = file.readBytes()
        shadowOf(application.contentResolver).registerInputStreamSupplier(uri) { bytes.inputStream() }
        return uri
    }

    fun release() = Unit
}
