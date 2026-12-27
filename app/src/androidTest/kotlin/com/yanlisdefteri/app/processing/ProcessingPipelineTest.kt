package com.yanlisdefteri.app.processing

import android.Manifest
import android.app.NotificationManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkManager
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import com.yanlisdefteri.app.processing.work.ProcessingScheduler
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

private const val TIMEOUT_MILLIS = 120_000L
private const val POLL_MILLIS = 200L
private const val PAGE_WIDTH = 1600
private const val PAGE_HEIGHT = 2000

private const val ANALYSIS =
    """{"sorular":[{"ana":true,"no":3,"kutu":[0,0,1000,600],"tam":true,"ders":"Matematik","konu":"Üslü İfadeler",""" +
        """"tip":"metin","zorluk":"orta","emin":95}],"komutlar":{"golge":"güçlü"},"tekrar_cek":false}"""

/** Gerçek OpenCV, veri katmanı ve WorkManager ile sıradan kayda kadar. */
@RunWith(AndroidJUnit4::class)
class ProcessingPipelineTest {
    private val application = ApplicationProvider.getApplicationContext<YanlisDefteriApplication>()
    private val data = application.container.data
    private val processing = application.container.processing
    private val notifications = application.getSystemService(NotificationManager::class.java)
    private val photoIds = mutableListOf<String>()
    private val sources = mutableListOf<File>()

    @Before
    fun allowNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry
                .getInstrumentation()
                .uiAutomation
                .grantRuntimePermission(application.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        notifications.cancelAll()
    }

    @After
    fun cleanUp() =
        runBlocking<Unit> {
            val manager = WorkManager.getInstance(application)
            manager.cancelUniqueWork(ProcessingScheduler.PROCESSING_WORK).result.get()
            manager.cancelUniqueWork(ProcessingScheduler.LABEL_WORK).result.get()
            data.questions.delete(questions().map { it.id })
            photoIds.forEach { data.photoQueue.discard(it) }
            data.settings.setConnection("", "")
            sources.forEach { it.delete() }
            notifications.cancelAll()
        }

    @Test
    fun drawnPagesBecomeQuestionsWithFiles() =
        runBlocking<Unit> {
            data.settings.setConnection("", "")

            process(page(), page(exifRotated = true))

            val saved = questions()
            assertEquals(photoIds.toSet(), saved.map { it.photoId }.toSet())
            saved.forEach {
                assertTrue(data.files.file(it.imageFile).length() > 0)
                assertTrue(data.files.file(it.thumbFile).length() > 0)
                // Yan yatmış dosya da dik işlenmiş olmalı: metin bloğu enlemesinedir.
                assertTrue("${it.widthPx}x${it.heightPx}", it.widthPx > it.heightPx)
                assertEquals(TagState.OFF, it.tagState)
                assertEquals(0, it.recipe.quarterTurns)
            }
            awaitResultNotification()
        }

    @Test
    fun assistantLabelsAndCommandsAreApplied() =
        runBlocking<Unit> {
            server().use { server ->
                connect(server)

                process(page())

                val saved = questions().single()
                assertEquals(TagState.DONE, saved.tagState)
                assertEquals(Subject.MATH, saved.subject)
                assertEquals("mat.uslu-ifadeler", saved.topicId)
                assertEquals(3, saved.questionNo)
                assertTrue(saved.recipe.shadow > 70)
            }
        }

    @Test
    fun offlineQuestionIsSavedAsPendingAndLabelledLater() =
        runBlocking<Unit> {
            // 1 numaralı kapıda dinleyen yoktur.
            data.settings.setConnection("http://127.0.0.1:1", "deneme-modeli")

            process(page())

            val pending = questions()
            assertTrue(pending.isNotEmpty())
            assertEquals(setOf(TagState.PENDING), pending.map { it.tagState }.toSet())
            assertEquals(setOf(QuestionStatus.SAVED), pending.map { it.status }.toSet())

            server().use { server ->
                connect(server)
                processing.workerDependencies.labelRunner.run()

                await { questions().all { it.tagState == TagState.DONE } }
                assertEquals(setOf(Subject.MATH), questions().map { it.subject }.toSet())
            }
        }

    private suspend fun process(vararg pages: File) {
        val summary =
            processing.importService.importImages(pages.map(Uri::fromFile), null, PhotoSource.GALLERY)
        photoIds += summary.photoIds
        assertEquals(pages.size, summary.photoIds.size)
        await {
            val batch = data.photoQueue.observeCurrent().first()
            batch != null && batch.finishedAt != null
        }
        val batch = checkNotNull(data.photoQueue.observeCurrent().first())
        val states =
            data.photoQueue
                .observePhotos(batch.batchId)
                .first()
                .filter { it.id in photoIds }
                .map { it.state to it.retakeCode }
        assertEquals(List(pages.size) { PhotoState.DONE to null }, states)
    }

    private suspend fun questions(): List<QuestionEntity> =
        (
            data.questions.observeByStatus(QuestionStatus.DRAFT).first() +
                data.questions.observeByStatus(QuestionStatus.SAVED).first()
        ).filter { it.photoId in photoIds }

    private suspend fun await(condition: suspend () -> Boolean) {
        withTimeout(TIMEOUT_MILLIS) {
            while (!condition()) delay(POLL_MILLIS)
        }
    }

    private suspend fun awaitResultNotification() {
        await { notifications.activeNotifications.any { it.id == ProcessingNotifications.RESULT_ID } }
        assertNotNull(notifications.activeNotifications.single { it.id == ProcessingNotifications.RESULT_ID })
    }

    private fun server(): MockWebServer {
        val server = MockWebServer()
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val check = request.body?.utf8()?.contains("telefonda düzeltilmiş") == true
                    val content = if (check) """{"tamam":true}""" else ANALYSIS
                    return MockResponse
                        .Builder()
                        .body("""{"choices":[{"message":{"content":${JSONObject.quote(content)}}}]}""")
                        .build()
                }
            }
        server.start()
        return server
    }

    private suspend fun connect(server: MockWebServer) {
        data.settings.setConnection("http://127.0.0.1:${server.port}", "deneme-modeli")
    }

    /** Kodla çizilmiş sahte soru sayfası; [exifRotated] ise pikseller yan, yön bilgisi EXIF'tedir. */
    private fun page(exifRotated: Boolean = false): File {
        val upright = drawPage()
        val stored =
            if (exifRotated) {
                val turn = Matrix().apply { setRotate(-90f) }
                Bitmap.createBitmap(upright, 0, 0, upright.width, upright.height, turn, true)
            } else {
                upright
            }
        val file = File(application.cacheDir, "sayfa-${sources.size}.jpg")
        file.outputStream().use { stored.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        if (exifRotated) {
            ExifInterface(file).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
                saveAttributes()
            }
        }
        sources += file
        return file
    }

    private fun drawPage(): Bitmap {
        val bitmap = Bitmap.createBitmap(PAGE_WIDTH, PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(242, 242, 240))
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 44f
            }
        val lines =
            listOf(
                "3. Bir kırtasiyede satılan ürünlerin fiyatları verilmiştir.",
                "Öğrenciler 3,5 kilogram şeker ile 12 litre süt almıştır.",
                "Ali'nin kumbarasındaki paraların toplamı kaç liradır?",
                "Buna göre aşağıdaki ifadelerden hangisi doğrudur?",
                "Dikdörtgenin kısa kenarı 24, uzun kenarı 36 santimetredir.",
                "Kutudan seçilen bir topun mavi olma olasılığı nedir?",
                "A) 120        B) 140        C) 160        D) 170",
            )
        lines.forEachIndexed { index, line -> canvas.drawText(line, 110f, 300f + index * 80f, paint) }
        return bitmap
    }
}
