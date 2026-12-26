package com.yanlisdefteri.app.ui.topics

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.ui.home.DataHomeSource
import com.yanlisdefteri.app.ui.navigation.AppNavHost
import com.yanlisdefteri.app.ui.navigation.TopicsSources
import com.yanlisdefteri.app.ui.navigation.topicsDestinations
import com.yanlisdefteri.app.ui.notebook.DataNotebookSource
import com.yanlisdefteri.app.ui.notebook.SynchronousImages
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.book.BookSave
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.AiTags
import com.yanlisdefteri.data.question.Change
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.question.QuestionPatch
import com.yanlisdefteri.data.queue.NewPhoto
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

private const val BOOK = "Deneme kitabı"
private const val OTHER_BOOK = "Başka kitap"
private const val EXPONENTS_NAME = "Üslü İfadeler"
private const val PRESSURE_NAME = "Basınç"
private const val WAIT_MS = 10_000L

/** Uzun ekran: listedeki bütün sorular birlikte çizilir. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h3000dp")
class TopicsToNotebookTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val container = ApplicationProvider.getApplicationContext<YanlisDefteriApplication>().container
    private val data = container.data

    private fun file(folder: StoreFolder) = data.files.write(folder, "jpg") { it.write(1) }

    private fun question(
        subject: Subject,
        topicId: String,
    ) = NewQuestion(
        QuestionImage(
            recipe = EditRecipe(),
            imageFile = file(StoreFolder.QUESTIONS),
            thumbFile = file(StoreFolder.THUMBS),
            widthPx = 900,
            heightPx = 600,
            textHeightPx = 31.5,
            sourceDpi = 320,
            hasColor = false,
            lowQuality = false,
            contentHash = byteArrayOf(1),
        ),
        AiTags(subject = subject, topicId = topicId),
    )

    private suspend fun tag(
        id: String,
        book: String,
        test: String,
    ) {
        val saved = data.books.add(book, Subject.MATH)
        val bookId = if (saved is BookSave.NameTaken) saved.existing.id else (saved as BookSave.Saved).book.id
        data.questions.update(listOf(id), QuestionPatch(bookId = Change(bookId), testName = Change(test)))
    }

    @Before
    fun saveQuestions() =
        runBlocking {
            data.photoQueue.enqueue(listOf(NewPhoto(file(StoreFolder.ORIGINALS), PhotoSource.CAMERA)))
            val photo = checkNotNull(data.photoQueue.claimNext())
            val ids =
                data.photoQueue.complete(
                    photo.id,
                    listOf(
                        question(Subject.MATH, PROBABILITY),
                        question(Subject.MATH, PROBABILITY),
                        question(Subject.MATH, EXPONENTS),
                        question(Subject.SCIENCE, PRESSURE),
                    ),
                )
            tag(ids[0], BOOK, "7")
            tag(ids[1], OTHER_BOOK, "7")
            tag(ids[2], BOOK, "8")
            data.questions.save(ids)
        }

    private fun waitFor(text: String) =
        compose.waitUntil(WAIT_MS) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun tab(label: String) =
        compose.onNode(
            hasText(label) and isSelectable() and
                hasAnyAncestor(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Ana menü")),
        )

    // MainActivity'nin kurulumu: arka planda süren görsel çözme test JVM'ini düşürmesin.
    private fun showApp() {
        val homeSource = DataHomeSource(data, container.curriculum, container.clock)
        val notebookSource = DataNotebookSource(data, container.curriculum)
        val topicsSources = TopicsSources(container.curriculum, data.questions.observeEntries())
        compose.setContent {
            YanlisDefteriTheme {
                SynchronousImages {
                    AppNavHost(homeSource, notebookSource, container.clock) { topicsDestinations(it, topicsSources) }
                }
            }
        }
    }

    private fun openTopics() {
        showApp()
        tab("Konular").performClick()
        waitFor("3 yanlış tekrar bekliyor. En çok $PROBABILITY_NAME.")
    }

    private fun assertNotebookShows(vararg topicNames: String) {
        waitFor("${topicNames.size} soru gösteriliyor, toplam 4")
        listOf(PROBABILITY_NAME, EXPONENTS_NAME, PRESSURE_NAME).forEach { name ->
            val shown = compose.onAllNodesWithContentDescription("$name seç").fetchSemanticsNodes().size
            check(shown == topicNames.count { it == name }) { "$name: $shown" }
        }
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun topicOpensOnlyItsQuestionsAndBackReturnsToTheMap() {
        openTopics()

        compose.onNodeWithText(PROBABILITY_NAME).performScrollTo().performClick()
        assertNotebookShows(PROBABILITY_NAME, PROBABILITY_NAME)
        back()

        waitFor("3 ve üstü")
        tab("Konular").assertIsSelected()
    }

    @Test
    fun rankingTopicOpensTheNotebookAndBackStepsThroughEachScreen() {
        openTopics()
        compose.onNodeWithContentDescription("Liste olarak gör").performClick()
        // Alt başlık liste yüklenirken de çizilir; satırın kendisi beklenir.
        val row = hasText(PRESSURE_NAME) and hasText(Subject.SCIENCE.displayName)
        compose.waitUntil(WAIT_MS) { compose.onAllNodes(row).fetchSemanticsNodes().isNotEmpty() }

        compose.onNode(row).performClick()
        assertNotebookShows(PRESSURE_NAME)
        back()
        waitFor("Çoktan aza, bütün dersler")
        compose.onNodeWithContentDescription("Geri").performClick()

        waitFor("3 ve üstü")
        tab("Konular").assertIsSelected()
    }

    @Test
    fun bookAndTestOpenOnlyTheirQuestionsAndBackReturnsToTheBooks() {
        openTopics()
        compose.onNodeWithText("Kitaplar").performClick()
        waitFor(BOOK)

        compose.onNodeWithText(BOOK).performClick()
        assertNotebookShows(PROBABILITY_NAME, EXPONENTS_NAME)
        back()
        waitFor(OTHER_BOOK)
        compose.onNodeWithText("Kitaplar").assertIsSelected()

        // İki kitapta da "Test 7" var; ilk kitabınki iki testli olandır.
        compose.onNodeWithText("Test 8").assertExists()
        compose.onAllNodesWithText("Test 7")[0].performClick()
        assertNotebookShows(PROBABILITY_NAME)
        back()

        waitFor(OTHER_BOOK)
        compose.onNodeWithText("Kitaplar").assertIsSelected()
        tab("Konular").assertIsSelected()
    }
}
