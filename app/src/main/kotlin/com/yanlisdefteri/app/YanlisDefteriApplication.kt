package com.yanlisdefteri.app

import android.app.Application
import android.util.Log
import androidx.work.Configuration
import androidx.work.DelegatingWorkerFactory
import com.yanlisdefteri.app.processing.work.ProcessingWorkerFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val TAG = "YanlisDefteri"

class YanlisDefteriApplication :
    Application(),
    Configuration.Provider {
    val container: AppContainer by lazy { AppContainer(this) }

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
}
