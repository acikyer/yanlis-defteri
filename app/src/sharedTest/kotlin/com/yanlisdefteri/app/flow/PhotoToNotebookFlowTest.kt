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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val TOPIC = "Üslü İfadeler"
private const val TOPIC_ID = "mat.uslu-ifadeler"
private const val OTHER_TOPIC = "Kareköklü İfadeler"
private const val OTHER_TOPIC_ID = "mat.karekoklu-ifadeler"
private const val TOLERANCE = 0.01
private const val NO_TOPIC = "Konusuz soru"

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

    private fun FlowRobot.chooseTopic(topic: String) {
        tap(hasText("Ders") and hasClickAction())
        see("Ders ve konu")
        tap("Matematik")
        tap(topic)
        tap("Tamam")
    }

    private fun FlowRobot.tagByHand() {
        chooseTopic(TOPIC)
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
        with(robot) {
            // 1 numaralı kapıda dinleyen yoktur; sorular etiket bekleyerek deftere girer.
            connect(1)
            importPage()
            see("Sonuç yok")
            tapDescription("Geri")
            tap("Defter")

            val row = hasText(NO_TOPIC) and hasClickAction()
            waitUntil { compose.onAllNodes(row).fetchSemanticsNodes().size == 2 }
            compose.onAllNodes(row)[0].performClick()
            see("Soru bilgisi")
            chooseTopic(OTHER_TOPIC)
            tap("Kaydet")
            waitUntil { created().any { it.topicId == OTHER_TOPIC_ID } }
            val mine = created().single { it.topicId == OTHER_TOPIC_ID }
            val untouched = created().single { it.id != mine.id }
            assertEquals(TagState.PENDING, mine.tagState)
            assertNull(mine.difficulty)

            server().use { server ->
                connect(server.port)
                runLabeling()
                waitUntil { created().all { it.tagState == TagState.DONE } }
            }

            val labelled = question(mine.id)
            assertEquals(Subject.MATH, labelled.subject)
            assertEquals(OTHER_TOPIC_ID, labelled.topicId)
            assertEquals(Difficulty.MEDIUM, labelled.difficulty)
            assertEquals(TOPIC_ID, question(untouched.id).topicId)
            see(OTHER_TOPIC)
        }
    }

    private fun FlowRobot.connect(port: Int) =
        runBlocking { data.settings.setConnection("http://127.0.0.1:$port", "deneme-modeli") }

    private fun server(): MockWebServer {
        val server = MockWebServer()
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse =
                    MockResponse
                        .Builder()
                        .body("""{"choices":[{"message":{"content":${JSONObject.quote(ANALYSIS)}}}]}""")
                        .build()
            }
        server.start()
        return server
    }
}
