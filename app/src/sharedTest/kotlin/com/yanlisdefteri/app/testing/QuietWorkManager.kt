package com.yanlisdefteri.app.testing

import android.app.Application
import android.content.Context
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.awaitCancellation
import java.util.concurrent.ConcurrentLinkedQueue

// Atılan görev çöp toplanınca iş "başarısız" olur; bu yüzden koşmadan saklanır.
private val parked = ConcurrentLinkedQueue<Runnable>()

/** İşler sıraya girer ama çalışmaz; testte OpenCV yüklenmez. İş kurulacaksa [factory] verilmelidir. */
fun initQuietWorkManager(
    application: Application,
    factory: WorkerFactory? = null,
) {
    val builder = Configuration.Builder().setExecutor { parked.add(it) }
    factory?.let(builder::setWorkerFactory)
    val configuration = builder.build()
    WorkManagerTestInitHelper.initializeTestWorkManager(application, configuration)
}

private class IdleWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = awaitCancellation()
}

/** Kurulan iş hiç bitmeden bekler; gerçek işçi Robolectric'te OpenCV yüzünden kurulamaz. */
object IdleWorkerFactory : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker = IdleWorker(appContext, workerParameters)
}
