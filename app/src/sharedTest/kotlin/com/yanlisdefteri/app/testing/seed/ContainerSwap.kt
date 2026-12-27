package com.yanlisdefteri.app.testing.seed

import androidx.work.WorkManager
import com.yanlisdefteri.app.AppContainer
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.review.DataReviewGateway
import com.yanlisdefteri.app.review.DataReviewSettingsGateway
import com.yanlisdefteri.data.DataContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

private const val SETTLE_MILLIS = 10_000L

/** Uygulamanın kabını testinkiyle değiştirir; açılışta kurulmuş kabın kaynakları önce kapatılır. */
internal fun YanlisDefteriApplication.replaceContainer(create: () -> AppContainer): AppContainer {
    settle("startup")
    val current = read("container\$delegate") as Lazy<*>
    val old = if (current.isInitialized()) current.value as AppContainer else null
    old?.let { close(it) }
    val container = create()
    write("container\$delegate", lazyOf(container))
    if (old != null) rebind(container)
    return container
}

// Açılış görevi her dalda yoktur; yoksa beklenecek bir şey de yoktur.
private fun YanlisDefteriApplication.settle(name: String) {
    if (javaClass.declaredFields.none { it.name == name }) return
    val job = read(name) as Job? ?: return
    runBlocking { withTimeout(SETTLE_MILLIS) { job.join() } }
}

// Aynı dosyada ikinci Room ve DataStore açılamaz; çalışan iş de eski kapta kalmamalı.
private fun YanlisDefteriApplication.close(old: AppContainer) {
    stopWidgetFollower()
    if (WorkManager.isInitialized()) WorkManager.getInstance(this).cancelAllWork().result.get()
    val delegate = old.read("data\$delegate") as Lazy<*>
    if (!delegate.isInitialized()) return
    val data = delegate.value as DataContainer
    val settings = checkNotNull(data.read("settingsStore"))
    settings.closeDataStore()
    val database = checkNotNull(checkNotNull(data.read("store")).read("db"))
    database.javaClass.getMethod("close").invoke(database)
}

private fun YanlisDefteriApplication.stopWidgetFollower() {
    val delegate = read("widgetFollower\$delegate") as Lazy<*>
    if (!delegate.isInitialized()) return
    val follower = checkNotNull(delegate.value)
    (follower.read("job") as Job?)?.cancel()
    follower.write("job", null)
}

// DataStore kapatma sunmaz; dosya ancak kendi kapsamı bitince bırakılır.
private fun Any.closeDataStore() {
    val store = checkNotNull(dataStoreField()) { "Ayar deposu bulunamadı" }
    val implementation = generateSequence(store) { it.dataStoreField() }.last()
    val scope = implementation.read("scope") as CoroutineScope
    scope.cancel()
    runBlocking { withTimeout(SETTLE_MILLIS) { scope.coroutineContext.job.join() } }
}

private fun Any.dataStoreField(): Any? = fields().firstNotNullOfOrNull { name -> read(name)?.takeIf { it.isDataStore() } }

private fun Any.isDataStore(): Boolean {
    val loader = YanlisDefteriApplication::class.java.classLoader
    return Class.forName("androidx.datastore.core.DataStore", false, loader).isInstance(this)
}

// Eski kabı tutmuş olabilecek diğer tembel alanlar yeni kaba bağlanır.
private fun YanlisDefteriApplication.rebind(container: AppContainer) {
    write(
        "reviewGateway\$delegate",
        lazy { DataReviewGateway(container.data, container.curriculum, container.clock, getString(R.string.review_no_topic)) },
    )
    write("reviewSettingsGateway\$delegate", lazy { DataReviewSettingsGateway(container.data.settings) })
    rebindWorkers(container)
}

// İşçi üreticisi her dalda yoktur; varsa eski kabın bağımlılığını saklamış olabilir.
private fun YanlisDefteriApplication.rebindWorkers(container: AppContainer) {
    if ("workerFactory" !in fields()) return
    val factories = checkNotNull(read("workerFactory")).read("factories") as List<*>
    factories.filterNotNull().filter { "dependencies" in it.fields() }.forEach { factory ->
        factory.write("dependencies", lazy { container.property("processing").property("workerDependencies") })
    }
}
