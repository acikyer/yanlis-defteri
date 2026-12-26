package com.yanlisdefteri.app.flow

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.QuestionStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

private const val TOPIC = "Üslü İfadeler"
private const val TOPIC_ID = "mat.uslu-ifadeler"
private const val OTHER_TOPIC = "Kareköklü İfadeler"
private const val OTHER_TOPIC_ID = "mat.karekoklu-ifadeler"
private const val TOLERANCE = 0.01

private const val ANALYSIS =
    """{"sorular":[{"ana":true,"no":1,"kutu":[0,0,1000,500],"tam":true,"ders":"Matematik","konu":"Üslü İfadeler",""" +
        """"tip":"metin","zorluk":"orta","emin":95}],"komutlar":{},"tekrar_cek":false}"""

/** Fotoğraftan deftere: gerçek ekranlar, Room, işlem hattı ve OpenCV. */
@RunWith(AndroidJUnit4::class)
class PhotoToNotebookFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val robot by lazy { FlowRobot(compose) }

    @Before
    fun setUp() {
        robot.setUp()
    }

    @After
    fun tearDown() {
        robot.tearDown()
    }

    @Test
    fun sharedPageIsCorrectedTaggedAndSavedToTheNotebook() =
        with(robot) {
            importPage()
            see("2 soru hazır")
            val (first, second) = created()
            val original = first.imageFile

            tapDescription("Soru 1, Konu yok")
            see("Düzeltme")
            tap("Gölge")
            node(hasContentDescription("Gölge ayarı"))
                .performTouchInput { click(Offset(width * 0.95f, centerY)) }
            compose.waitForIdle()
            tap("Tamam")

            see("Soru bilgisi")
            val corrected = question(first.id)
            assertNotEquals(first.recipe.shadow, corrected.recipe.shadow)
            assertNotEquals(original, corrected.imageFile)
            tagByHand()
            tap("Kaydet")

            see("2 soru hazır")
            waitFor(hasContentDescription("Soru 1, $TOPIC"))
            assertEquals(QuestionStatus.DRAFT, question(first.id).status)
            tap("2 soruyu deftere kaydet")

            see("Defter")
            see(TOPIC)
            see("Matematik 1")
            waitFor(hasText(FlowRobot.BOOK_NAME, substring = true))
            val saved = question(first.id)
            assertEquals(QuestionStatus.SAVED, saved.status)
            assertEquals(QuestionStatus.SAVED, question(second.id).status)
            assertEquals(Subject.MATH, saved.subject)
            assertEquals(TOPIC_ID, saved.topicId)
            // Yalnız numara yazılan test adı kayıtta "Test n" olur.
            assertEquals("Test 7", saved.testName)
            assertEquals(MistakeReason.CARELESSNESS, saved.mistakeReason)
            val book = runBlocking { data.books.observe().first().single { it.id == saved.bookId } }
            assertEquals(FlowRobot.BOOK_NAME, book.name)
            assertEquals(corrected.imageFile, saved.imageFile)
            assertTrue(data.files.file(saved.imageFile).length() > 0)
        }

    private fun FlowRobot.tagByHand() {
        tap(hasText("Ders") and hasClickAction())
        see("Ders ve konu")
        tap("Matematik")
        tap(TOPIC)
        tap("Tamam")
        tap(hasText("Kitap") and hasClickAction())
        see("Kitap ve test")
        tap("Yeni kitap ekle")
        type("Kitap adı", FlowRobot.BOOK_NAME)
        tap("Ekle")
        type("Test", "7")
        tap("Tamam")
        tap("Dikkatsizlik")
    }

    @Test
    fun addedFrameBecomesASeparateQuestionMatchingTheUsersFrame() =
        with(robot) {
            importPage()
            see("2 soru hazır")
            val old = created()
            assertEquals(2, old.size)

            tapDescription("Soru 1, Konu yok")
            tap("Kırp")
            see("Soruları ayır")
            tap("Çerçeve ekle")
            waitFor(hasContentDescription("3. çerçeve"))
            val added = compose.onNode(hasContentDescription("çerçeve", substring = true) and isSelected())
            added.performTouchInput {
                down(center)
                moveBy(Offset(0f, height * 0.4f))
                up()
            }
            added.performTouchInput {
                down(bottomRight)
                moveBy(Offset(-width * 0.25f, 0f))
                up()
            }
            compose.waitForIdle()
            val expected = userFrame(checkNotNull(old.first().recipe.crop))
            tap("3 soruyu ayrı ayrı kes")

            see("3 soru hazır")
            waitUntil { created().size == 3 }
            old.forEach {
                val kept = question(it.id)
                assertEquals(it.imageFile, kept.imageFile)
                assertEquals(it.recipe, kept.recipe)
            }
            val new = created().single { fresh -> old.none { it.id == fresh.id } }
            val crop = checkNotNull(new.recipe.crop)
            assertEquals(expected.left, crop.left, TOLERANCE)
            assertEquals(expected.top, crop.top, TOLERANCE)
            assertEquals(expected.right, crop.right, TOLERANCE)
            assertEquals(expected.bottom, crop.bottom, TOLERANCE)
            waitFor(hasContentDescription("Soru 3, Konu yok"))
        }

    /** Ekrandaki seçili çerçevenin fotoğrafa göre yeri; ölçek, kayıtlı kırpması bilinen çerçeveden çıkar. */
    private fun FlowRobot.userFrame(topCrop: NormRect): NormRect {
        fun bounds(selected: Boolean): List<Rect> {
            val frames = hasContentDescription("çerçeve", substring = true)
            val matcher = frames and if (selected) isSelected() else isSelected().not()
            return compose
                .onAllNodes(matcher)
                .fetchSemanticsNodes()
                // "Çerçeve ekle" ve "Çerçeveyi sil" düğmeleri sayılmaz.
                .map { Rect(it.positionInRoot, Size(it.size.width.toFloat(), it.size.height.toFloat())) }
        }
        val reference = bounds(false).minBy { it.top }
        val mine = bounds(true).single()
        val scaleX = (topCrop.right - topCrop.left) / reference.width
        val scaleY = (topCrop.bottom - topCrop.top) / reference.height
        return NormRect(
            topCrop.left + (mine.left - reference.left) * scaleX,
            topCrop.top + (mine.top - reference.top) * scaleY,
            topCrop.left + (mine.right - reference.left) * scaleX,
            topCrop.top + (mine.bottom - reference.top) * scaleY,
        )
    }

    @Test
    fun userTopicSurvivesALaterAssistantAnswer() {
        val analyses = AtomicInteger()
        server(analyses).use { server ->
            runBlocking { robot.data.settings.setConnection("http://127.0.0.1:${server.port}", "deneme-modeli") }
            with(robot) {
                importPage()
                see("1 soru hazır")
                val first = created().single()
                assertEquals(Subject.MATH, first.subject)
                assertEquals(TOPIC_ID, first.topicId)

                tapDescription("Soru 1, $TOPIC")
                tap("Tamam")
                see("Soru bilgisi")
                see("Matematik")
                see(TOPIC)
                see("Orta")
                tap(hasText("Konu") and hasClickAction())
                tap(OTHER_TOPIC)
                tap("Tamam")
                tap("Kaydet")

                waitFor(hasContentDescription("Soru 1, $OTHER_TOPIC"))
                tapDescription("Soru 1, $OTHER_TOPIC")
                tap("Kırp")
                tap("Çerçeve ekle")
                tap("2 soruyu ayrı ayrı kes")
                waitUntil { analyses.get() == 2 && created().size == 2 }

                val kept = question(first.id)
                assertEquals(OTHER_TOPIC_ID, kept.topicId)
                assertEquals(Subject.MATH, kept.subject)
                assertEquals(first.difficulty, kept.difficulty)
                waitFor(hasContentDescription("Soru 1, $OTHER_TOPIC"))
            }
        }
    }

    private fun server(analyses: AtomicInteger): MockWebServer {
        val server = MockWebServer()
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val check = request.body?.utf8()?.contains("telefonda düzeltilmiş") == true
                    if (!check) analyses.incrementAndGet()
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
}
