package com.yanlisdefteri.app.e2e.correction

import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.QuestionKind
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@Suppress("TooManyFunctions") // Her test bir düğme ya da durumdur.
@RunWith(AndroidJUnit4::class)
class InfoPersistenceTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val harness by lazy { InfoDataHarness(compose) }
    private lateinit var questionId: String

    @Before
    fun openQuestion() {
        questionId = harness.storeQuestion()
        harness.launch()
        harness.open(questionId)
    }

    @After
    fun cleanUp() {
        harness.cleanUp()
        // FileProvider kök klasörleri süreç boyunca saklar; her testin klasörü ayrıdır.
        val cache = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
        (cache.get(null) as MutableMap<*, *>).clear()
    }

    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))

    private fun stored() = checkNotNull(harness.question(questionId))

    private fun teacherList() = runBlocking { harness.data.questions.observeTeacherList().first() }.map { it.id }

    private fun fillEverything() {
        harness.tap("Ders")
        harness.tap("Matematik")
        harness.scrollAndTap("Çarpanlar ve Katlar")
        harness.scrollAndTap("Günlük hayat")
        harness.scrollAndTap("Zor")
        harness.tap("Tamam")
        harness.scrollAndTap("Kitap")
        harness.scrollAndTap("Yeni kitap ekle")
        field("Kitap adı").performTextInput("Deneme seti")
        harness.tap("Ekle")
        harness.waitUntil { !harness.present("Kitap adı") }
        field("Test").performScrollTo().performTextReplacement("12A")
        field("Soru no").performScrollTo().performTextReplacement("15")
        harness.tap("Tamam")
        harness.scrollAndTap("İşlem hatası")
        harness.scrollAndTap("Öğretmene sor")
    }

    @Test
    @Covers("SOR-13", "SOR-11", "KIT-03", "KIT-06", "KIT-08", "DER-07")
    fun savedInformationSurvivesRestartingTheApp() {
        fillEverything()

        harness.tap("Kaydet")
        harness.waitFor(HOME)

        val book = harness.books().single()
        assertEquals("Deneme seti", book.name)
        val saved = stored()
        assertEquals(Subject.MATH, saved.subject)
        assertNotNull(saved.topicId)
        assertEquals(QuestionKind.DAILY_LIFE, saved.kind)
        assertEquals(Difficulty.HARD, saved.difficulty)
        assertEquals(book.id, saved.bookId)
        assertEquals("12A" to 15, saved.testName to saved.questionNo)
        assertEquals(MistakeReason.CALCULATION, saved.mistakeReason)
        assertTrue(saved.askTeacher)
        assertEquals(listOf(questionId), teacherList())

        harness.relaunch()
        harness.open(questionId)

        listOf("Matematik", "Çarpanlar ve Katlar", "Günlük hayat", "Zor", "Deneme seti", "12A", "15").forEach {
            compose.onNodeWithText(it, useUnmergedTree = true).assertExists()
        }
        compose.onNodeWithText("İşlem hatası").assertIsSelected()
        compose.onNodeWithText("Öğretmene sor").assertIsOn()

        harness.scrollAndTap("Öğretmene sor")
        harness.tap("Kaydet")
        harness.waitFor(HOME)
        assertFalse(stored().askTeacher)
        assertEquals(emptyList<String>(), teacherList())
    }

    @Test
    @Covers("KIT-06")
    fun lastBookAndTestAreReadyOnTheNextNewQuestion() {
        fillEverything()
        harness.tap("Kaydet")
        harness.waitFor(HOME)
        val next = harness.storeQuestion(saved = false)

        harness.relaunch()
        harness.open(next)

        harness.waitFor("Deneme seti")
        compose.onNodeWithText("12A", useUnmergedTree = true).assertExists()
    }

    @Test
    @Covers("SOR-22", "SOR-21")
    fun discardingLeavesTheStoredQuestionUntouched() {
        val before = stored()
        harness.scrollAndTap("İşlem hatası")

        harness.tapDescribed("Geri")
        harness.tap("Vazgeç")
        compose.onNodeWithText("İşlem hatası").assertIsSelected()
        harness.tapDescribed("Geri")
        harness.tap("Kaydetmeden çık")
        harness.waitFor(HOME)

        assertEquals(before, stored())
    }

    @Test
    @Covers("SOR-14", "SOR-20", "SOR-21")
    fun deletingAfterConfirmationRemovesTheQuestionAndItsImage() {
        val image = harness.file(stored().imageFile)

        harness.scrollAndTap("Soruyu sil")
        harness.tap("Vazgeç")
        assertNotNull(harness.question(questionId))
        harness.scrollAndTap("Soruyu sil")
        harness.tap("Sil")
        harness.waitFor(HOME)

        assertNull(harness.question(questionId))
        assertFalse(image.exists())
    }

    @Test
    @Covers("SOR-02")
    fun shareSendsAReadableCopyOfTheQuestionImage() {
        harness.tapDescribed("Paylaş")
        harness.waitUntil { harness.started.isNotEmpty() }

        val chooser = harness.started.single()
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        assertTrue(chooser.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        @Suppress("DEPRECATION")
        val send = checkNotNull(chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT))
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("image/png", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        @Suppress("DEPRECATION")
        val uri = checkNotNull(send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        assertEquals("content", uri.scheme)
        assertEquals(uri, send.clipData?.getItemAt(0)?.uri)
        val sent = harness.application.contentResolver.openInputStream(uri).use { checkNotNull(it).readBytes() }
        assertArrayEquals(harness.file(stored().imageFile).readBytes(), sent)
    }

    @Test
    @Covers("SOR-24")
    fun tappingTheImageOpensItsEditor() {
        harness.tapDescribed("Görseli düzelt")

        harness.waitFor("Tamam")
        harness.waitFor("Döndür")
        harness.back()
        harness.waitFor("Soru bilgisi")
    }
}
