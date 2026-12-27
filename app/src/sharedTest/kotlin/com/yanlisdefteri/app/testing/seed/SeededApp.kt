package com.yanlisdefteri.app.testing.seed

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.yanlisdefteri.app.AppContainer
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.testing.samples.SampleEntry
import com.yanlisdefteri.app.testing.samples.SampleNotebook
import com.yanlisdefteri.data.DataContainer
import kotlinx.coroutines.runBlocking
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import java.nio.ByteBuffer
import java.time.LocalDate

enum class Seed {
    EMPTY,

    /** 6 soru: 3 Matematik, 1 Fen, 1 Türkçe, 1 İnkılap; ikisi öğretmene sorulacak. */
    SMALL,
    FULL,
}

/** Test ya da sınıf için başlangıç verisi. */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CLASS)
annotation class Seeded(
    val value: Seed,
)

private val smallIndices = listOf(0, 1, 2, 6, 9, 12)

/** Aynı süreçte ikinci testin eski verinin üstüne yazmasını yakalar. */
private var seeded: YanlisDefteriApplication? = null

/** Etkinlik açılmadan önce uygulamanın gerçek veri katmanını doldurur; sıra numarası etkinlik kuralından küçük olmalıdır. */
class SeededApp : TestRule {
    private val clock = ShiftedClock()

    lateinit var container: AppContainer
        private set

    /** Yazılan örnekler; en yeni önce. */
    var entries: List<SampleEntry> = emptyList()
        private set

    /** Örnek numarasından soru kimliğine. */
    var ids: Map<Int, String> = emptyMap()
        private set

    val data: DataContainer get() = container.data

    val today: LocalDate get() = LocalDate.now(clock)

    fun samples(seed: Seed): List<SampleEntry> {
        val all = SampleNotebook(clock).entries
        return when (seed) {
            Seed.EMPTY -> emptyList()
            Seed.SMALL -> smallIndices.map(all::get)
            Seed.FULL -> all
        }
    }

    /** Defteri boşaltıp verilen örnekleri yazar. */
    suspend fun reset(samples: List<SampleEntry>) {
        val seeder = SampleSeeder(data, clock)
        seeder.clear()
        ids = seeder.seed(samples)
        entries = samples.sortedBy { it.id }
    }

    override fun apply(
        base: Statement,
        description: Description,
    ): Statement =
        object : Statement() {
            override fun evaluate() {
                loadNativeRuntime()
                container = install(ApplicationProvider.getApplicationContext())
                val annotation =
                    description.getAnnotation(Seeded::class.java)
                        ?: description.testClass?.getAnnotation(Seeded::class.java)
                runBlocking { reset(samples(annotation?.value ?: Seed.SMALL)) }
                base.evaluate()
            }
        }

    // Robolectric'in yerel sabitleri ilk kez iki iş parçacığından yüklenirse test süreci düşer.
    private fun loadNativeRuntime() {
        val bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        bitmap.copyPixelsToBuffer(ByteBuffer.allocate(bitmap.byteCount))
        bitmap.recycle()
    }

    // Üretim kodu değişmeden geçmiş tarihli kayıt yazmak için kap, kaydırılabilir saatle kurulur.
    private fun install(application: YanlisDefteriApplication): AppContainer {
        check(seeded !== application) { "Uygulama daha önce dolduruldu; her test ayrı süreçte (Test Orchestrator) koşmalı" }
        seeded = application
        // Açılıştaki yarım iş kurtarması kabı önceden kurar; bitmeden değiştirilirse eski kapla yarışır.
        runBlocking { application.startup.join() }
        val field = YanlisDefteriApplication::class.java.getDeclaredField("container\$delegate")
        field.isAccessible = true
        val container = AppContainer(application, clock)
        field.set(application, lazyOf(container))
        return container
    }
}
