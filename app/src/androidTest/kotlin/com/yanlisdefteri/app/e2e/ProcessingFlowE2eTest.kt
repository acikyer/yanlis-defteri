package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.intent.rule.IntentsRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.e2e.processing.ProcessingPages
import com.yanlisdefteri.app.flow.FlowDevice
import com.yanlisdefteri.app.flow.FlowRobot
import com.yanlisdefteri.app.flow.see
import com.yanlisdefteri.app.flow.tap
import com.yanlisdefteri.app.flow.tapDescription
import com.yanlisdefteri.app.flow.twoQuestionPage
import com.yanlisdefteri.app.flow.waitFor
import com.yanlisdefteri.app.flow.waitUntil
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.ai.AiMode
import com.yanlisdefteri.app.testing.ai.AiReply
import com.yanlisdefteri.app.testing.ai.FakeAiAnswer
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import com.yanlisdefteri.app.testing.system.IntentStubs
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

private const val QUEUE_SAVED = "Kaydedildi, etiket bekliyor"
private const val LATE_REPLY_MILLIS = 5_000L

private data class Expected(
    val subject: Subject,
    val topic: String,
    val topicId: String,
)

private val expected =
    listOf(
        Expected(Subject.MATH, "Üslü İfadeler", "mat.uslu-ifadeler"),
        Expected(Subject.SCIENCE, "Basınç", "fen.basinc"),
        Expected(Subject.TURKISH, "Fiilimsi", "tur.fiilimsi"),
    )

/** İşlem hattının ekrandan görünen akışları: gerçek etkinlik, veritabanı ve OpenCV, sahte sunucu. */
@RunWith(AndroidJUnit4::class)
class ProcessingFlowE2eTest {
    @get:Rule(order = 0)
    val intents = IntentsRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val robot by lazy { FlowRobot(compose) }
    private val pages by lazy { ProcessingPages(File(robot.application.cacheDir, "e2e-flow-pages")) }
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        robot.setUp()
    }

    @After
    fun tearDown() {
        try {
            scenario?.close()
            robot.tearDown()
        } finally {
            pages.delete()
        }
    }

    @Test
    @Covers("AKIS-03")
    fun threePickedPhotosAreProcessedCheckedAndSavedWithTheirTopics() =
        with(robot) {
            FakeAiServer().use { server ->
                server.enqueue(*expected.map(::answer).toTypedArray())
                connect(server)
                val files = listOf(pages.question(0), pages.question(1), twoQuestionPage(application.cacheDir))
                val uris = files.map { FlowDevice.share(application, it) }
                IntentStubs.photoPicker(uris)
                IntentStubs.openDocument(uris)
                scenario = ActivityScenario.launch(MainActivity::class.java)

                tap("Galeri")
                tap("Sistem galerisinden seç")
                tap("3 fotoğrafı işle")
                tap("Sonuçları gör")

                see("3 soru hazır")
                expected.forEach { waitFor(hasContentDescription(", ${it.topic}", substring = true)) }
                tap(hasContentDescription(", ${expected[0].topic}", substring = true))
                see("Düzeltme")
                tap("Tamam")
                see("Soru bilgisi")
                see(expected[0].subject.mediumName)
                see(expected[0].topic)
                tapDescription("Geri")
                tap("3 soruyu deftere kaydet")

                see("Defter")
                see("3 soru")
                // Üçüncü konu ekrana sığmayabilir; ders çiplerinden sonraki liste kaydırılır.
                expected.forEach {
                    val lists = compose.onAllNodes(hasScrollToNodeAction())
                    lists[lists.fetchSemanticsNodes().lastIndex].performScrollToNode(hasText(it.topic))
                    see(it.topic)
                }
                val saved = created()
                assertEquals(List(3) { QuestionStatus.SAVED }, saved.map { it.status })
                assertEquals(
                    expected.map { it.subject to it.topicId }.toSet(),
                    saved.map { it.subject to it.topicId }.toSet(),
                )
            }
        }

    @Test
    @Covers("AKIS-09")
    fun rejectedKeyKeepsThePhotoAndLabelsItLater() =
        failureKeepsThePhotoAndLabelsLater(
            AiMode.UNAUTHORIZED,
            "Yapay zekâ ayarı kabul edilmedi, Ayarlar'dan adres, anahtar ve modeli kontrol et",
        )

    @Test
    @Covers("AKIS-09")
    fun serverErrorKeepsThePhotoAndLabelsItLater() =
        failureKeepsThePhotoAndLabelsLater(AiMode.SERVER_ERROR, "Yapay zekâ sunucusu yanıt vermiyor, yeniden denenecek")

    @Test
    @Covers("AKIS-09")
    fun brokenJsonKeepsThePhotoAndLabelsItLater() =
        failureKeepsThePhotoAndLabelsLater(
            AiMode.MALFORMED,
            "Yapay zekâ yanıtı okunamadı, Ayarlar'dan modeli kontrol et",
        )

    @Test
    @Covers("AKIS-09")
    fun lateReplyShowsTheRunningStepAndThenTheResult() =
        with(robot) {
            val late = AiReply(AiMode.DELAYED, delayMillis = LATE_REPLY_MILLIS)
            FakeAiServer(fallback = late, checkFallback = late).use { server ->
                connect(server)

                submit(pages.question())

                see("Soru aranıyor")
                tap("Sonuçları gör")
                see("1 soru hazır")
                waitFor(hasContentDescription("Soru 1, Üçgenler"))
            }
        }

    @Test
    @Covers("AKIS-10")
    fun outOfRangeAnswerIsClippedAndTheUnknownTopicAsksForACheck() =
        with(robot) {
            val wild = AiReply(AiMode.OUT_OF_RANGE)
            FakeAiServer(fallback = wild, checkFallback = wild).use { server ->
                connect(server)
                submit(pages.question())
                tap("Sonuçları gör")
                see("1 soru hazır")

                val question = created().single()
                val standard = EditRecipe()
                assertEquals(0, question.recipe.quarterTurns)
                assertNull(question.recipe.corners)
                assertEquals(standard.contrast, question.recipe.contrast)
                assertEquals(100, question.recipe.shadow)
                assertEquals(100, question.recipe.sharpness)
                assertNull(question.topicId)

                tapDescription("Soru 1, Konu yok")
                see("Düzeltme")
                tap("Tamam")
                see("Soru bilgisi")
                waitFor(hasText("Konu") and hasText("Kontrol et") and hasClickAction())
            }
        }

    private fun answer(it: Expected) =
        AiReply(answer = FakeAiAnswer.build(listOf(FakeAiAnswer.Question(subject = it.subject.displayName, topic = it.topic))))

    private fun FlowRobot.submit(file: File) {
        scenario = launchShare(FlowDevice.share(application, file))
        tap("1 fotoğrafı işle")
    }

    private fun failureKeepsThePhotoAndLabelsLater(
        mode: AiMode,
        reason: String,
    ) = with(robot) {
        val failure = AiReply(mode)
        FakeAiServer(fallback = failure, checkFallback = failure).use { server ->
            connect(server)

            submit(pages.question())

            see(QUEUE_SAVED)
            see(reason)
            tapDescription("Geri")
            tap("Defter")
            tap(hasText("Konusuz soru") and hasClickAction())
            see("Soru bilgisi")
            see("$reason. İstersen elle de doldurabilirsin.")
            val waiting = created().single()
            assertEquals(TagState.PENDING, waiting.tagState)
            assertTrue(data.files.file(waiting.imageFile).length() > 0)
            val photo = runBlocking { data.photoQueue.observeCurrent().first() }
            val original =
                runBlocking {
                    data.photoQueue
                        .observePhotos(checkNotNull(photo).batchId)
                        .first()
                        .single()
                        .originalFile
                }
            assertTrue(data.files.file(original).length() > 0)

            server.fallback = AiReply()
            runLabeling()

            waitUntil { question(waiting.id).tagState == TagState.DONE }
            see("Üçgenler")
            assertTrue(data.files.file(original).length() > 0)
        }
    }
}
