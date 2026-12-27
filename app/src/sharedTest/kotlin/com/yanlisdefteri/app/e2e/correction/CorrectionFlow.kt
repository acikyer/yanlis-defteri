@file:Suppress("InvalidPackageDeclaration", "ktlint:standard:package-name")

// flow paketinin altında: Robolectric'in OpenCV köprü ayarı yalnız oradaki testlere uygulanır.
package com.yanlisdefteri.app.flow.correction

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.core.app.ActivityScenario
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.flow.FlowDevice
import com.yanlisdefteri.app.flow.FlowRobot
import com.yanlisdefteri.app.flow.see
import com.yanlisdefteri.app.flow.tap
import com.yanlisdefteri.app.flow.waitUntil
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import com.yanlisdefteri.app.testing.ai.FakeAiAnswer
import com.yanlisdefteri.app.testing.samples.SampleImages
import com.yanlisdefteri.app.testing.samples.SamplePage
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.QuestionStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File

/** Gerçek MainActivity üzerinde düzeltme akışlarının ortak adımları. */
@Suppress("TooManyFunctions") // Akış testlerinin ortak adımları tek yerde durur.
internal class CorrectionFlow(
    compose: ComposeTestRule,
) {
    val robot = FlowRobot(compose)
    var scenario: ActivityScenario<MainActivity>? = null
        private set

    val data get() = robot.data

    fun setUp() = robot.setUp()

    fun tearDown() {
        try {
            close()
        } finally {
            robot.tearDown()
        }
    }

    fun close() {
        scenario?.close()
        scenario = null
    }

    fun connect(
        url: String,
        model: String,
    ) = runBlocking { data.settings.setConnection(url, model) }

    fun sample(page: SamplePage): File = SampleImages.write(page, newFile())

    /** Motorun okunamaz saydığı bulanıklık; [SamplePage.BLURRED] eşiğin altında kalmaz. */
    fun unreadablyBlurred(): File {
        val sharp = SampleImages.bitmap(SamplePage.CLEAN)
        val small = Bitmap.createScaledBitmap(sharp, sharp.width / BLUR, sharp.height / BLUR, true)
        val blurred = Bitmap.createScaledBitmap(small, sharp.width, sharp.height, true)
        return newFile().also { file -> file.outputStream().use { blurred.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
    }

    private fun newFile() = File.createTempFile("ornek", ".jpg", robot.application.cacheDir)

    private fun uri(file: File): Uri = FlowDevice.share(robot.application, file)

    private fun launch(intent: Intent) {
        close()
        scenario = ActivityScenario.launch(intent)
    }

    private fun main() = Intent(robot.application, MainActivity::class.java)

    fun openHome() = launch(main().setAction(Intent.ACTION_MAIN))

    /** Bildirime dokunulmuş gibi Sonuçlar ekranında açar. */
    fun openResults() =
        launch(main().putExtra(ProcessingNotifications.EXTRA_DESTINATION, ProcessingNotifications.DESTINATION_RESULTS))

    /** Sayfaları başka uygulamadan paylaşır, işletir ve Sonuçlar'a geçer. */
    fun shareAndProcess(vararg pages: File) {
        val uris = ArrayList(pages.map(::uri))
        val intent = main().setType("image/jpeg")
        if (uris.size == 1) {
            intent.setAction(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.single())
        } else {
            intent.setAction(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
        launch(intent)
        robot.tap("${pages.size} fotoğrafı işle")
        robot.tap("Sonuçları gör")
    }

    /** Ekran açmadan gerçek alım ve işlem hattıyla taslak hazırlar. */
    fun seed(vararg pages: File): List<String> {
        val uris = pages.map(::uri)
        val summary =
            runBlocking {
                robot.application.container.processing.importService
                    .importImages(uris, null, PhotoSource.SHARE)
            }
        awaitProcessed()
        return summary.photoIds
    }

    fun awaitProcessed() =
        robot.waitUntil {
            val batch = runBlocking { data.photoQueue.observeCurrent().first() }
            batch != null && batch.finished == batch.total
        }

    fun problems(): List<PhotoEntity> = runBlocking { data.photoQueue.observeProblems().first() }

    fun retakes() = problems().filter { it.state == PhotoState.RETAKE }

    fun drafts() = robot.created().filter { it.status == QuestionStatus.DRAFT }

    fun saved() = robot.created().filter { it.status == QuestionStatus.SAVED }

    fun originalFile(photoId: String): File =
        runBlocking {
            val batch = checkNotNull(data.photoQueue.observeCurrent().first())
            val photo = data.photoQueue.observePhotos(batch.batchId).first().single { it.id == photoId }
            data.files.file(photo.originalFile)
        }
}

/** Sayfadaki sıraya göre yerleri bilinen sorular için analiz yanıtı. */
internal fun analysisOf(vararg topics: String): String {
    val questions =
        topics.mapIndexed { index, topic ->
            val top = FIRST_TOP + index * STEP
            FakeAiAnswer.Question(number = index + 1, box = listOf(40, top, 960, top + HEIGHT), topic = topic)
        }
    return FakeAiAnswer.build(questions)
}

private const val BLUR = 32
private const val FIRST_TOP = 50
private const val STEP = 310
private const val HEIGHT = 290
