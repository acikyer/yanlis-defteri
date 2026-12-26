package com.yanlisdefteri.app.ui.topics

import android.content.Context
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.navigation.TopicRankingRoute
import com.yanlisdefteri.app.ui.navigation.TopicsRoute
import com.yanlisdefteri.app.ui.navigation.TopicsSources
import com.yanlisdefteri.app.ui.navigation.topicsGraph
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.data.book.BookSave
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.AiTags
import com.yanlisdefteri.data.question.Change
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.question.QuestionPatch
import com.yanlisdefteri.data.queue.NewPhoto
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val BOOK = "Deneme kitabı"
private const val QUESTION_COUNT = 3

@RunWith(AndroidJUnit4::class)
class TopicsDataTest {
    @get:Rule
    val compose = createComposeRule()

    private val data = DataContainer.create(ApplicationProvider.getApplicationContext<Context>())

    private fun file(folder: StoreFolder) = data.files.write(folder, "jpg") { it.write(1) }

    private fun question() =
        NewQuestion(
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
            AiTags(subject = Subject.MATH, topicId = PROBABILITY),
        )

    private suspend fun saveQuestions() {
        data.photoQueue.enqueue(listOf(NewPhoto(file(StoreFolder.ORIGINALS), PhotoSource.CAMERA)))
        val photo = checkNotNull(data.photoQueue.claimNext())
        val ids = data.photoQueue.complete(photo.id, List(QUESTION_COUNT) { question() })
        val book = (data.books.add(BOOK, Subject.MATH) as BookSave.Saved).book
        data.questions.update(ids, QuestionPatch(bookId = Change(book.id), testName = Change("7")))
        data.questions.save(ids)
    }

    private fun waitFor(text: String) =
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun savedQuestionsAppearOnTheMapTheRankingAndTheBooks() {
        compose.setContent {
            val navController = rememberNavController()
            YanlisDefteriTheme {
                NavHost(navController, startDestination = TopicsRoute) {
                    topicsGraph(
                        sources = TopicsSources(flowOf(CurriculumParser.bundled()), data.questions.observeEntries()),
                        onOpenTopic = {},
                        onOpenBook = { _, _ -> },
                        onOpenRanking = { navController.navigate(TopicRankingRoute) },
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
        waitFor("Bu derste henüz kayıt yok.")

        runBlocking { saveQuestions() }

        waitFor("$QUESTION_COUNT yanlış tekrar bekliyor. En çok $PROBABILITY_NAME.")
        compose.onNodeWithContentDescription("Liste olarak gör").performClick()
        // Konu adı haritada da yazar; ders adıyla birlikte yalnız liste satırında bulunur.
        val row = hasText(PROBABILITY_NAME) and hasText(Subject.MATH.displayName)
        compose.waitUntil(10_000) { compose.onAllNodes(row).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Geri").performClick()
        waitFor("Kitaplar")
        compose.onNodeWithText("Kitaplar").performClick()
        waitFor(BOOK)
        compose.onNodeWithText("Test 7").assertExists()
    }
}
