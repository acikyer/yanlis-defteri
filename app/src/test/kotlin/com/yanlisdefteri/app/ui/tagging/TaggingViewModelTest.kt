package com.yanlisdefteri.app.ui.tagging

import androidx.lifecycle.SavedStateHandle
import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.QuestionKind
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class TaggingViewModelTest {
    private val gateway = FakeTaggingGateway()
    private val handle = SavedStateHandle()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = TaggingViewModel(gateway, "q5", handle)

    private fun TaggingViewModel.send(vararg events: TaggingEvent) = events.forEach(::onEvent)

    @Test
    fun arrivingLabelsFillOnlyUntouchedFields() {
        gateway.info.value = QuestionInfo(labelPending = true)
        val model = viewModel()
        model.send(
            TaggingEvent.OpenPage(TagPage.LESSON),
            TaggingEvent.SelectDifficulty(Difficulty.HARD),
            TaggingEvent.ConfirmPage,
        )

        gateway.info.value = SAMPLE_INFO

        assertEquals(SAMPLE_TAGS.copy(difficulty = Difficulty.HARD), model.state.value.tags)
        assertTrue(
            model.state.value.review
                .isEmpty(),
        )
    }

    @Test
    fun labelsArrivingWhileAPageIsOpenKeepThatPagesChoices() {
        gateway.info.value = QuestionInfo(labelPending = true)
        val model = viewModel()
        model.send(TaggingEvent.OpenPage(TagPage.LESSON), TaggingEvent.SelectSubject(Subject.SCIENCE))

        gateway.info.value = SAMPLE_INFO

        val tags = model.state.value.tags
        assertEquals(Subject.SCIENCE, tags.subject)
        assertEquals(null, tags.topicId)
        assertEquals(QuestionKind.FIGURE, tags.type)
    }

    @Test
    fun doneApprovesValuesThatNeedReviewAndKeepsThem() {
        val model = viewModel()
        model.send(TaggingEvent.OpenPage(TagPage.LESSON), TaggingEvent.ConfirmPage)
        assertTrue(
            model.state.value.review
                .isEmpty(),
        )
        // Onay değeri değiştirmese de çıkarken kontrol rozetinin kaybı sorulur.
        assertTrue(model.state.value.dirty)

        gateway.info.value = SAMPLE_INFO.copy(tags = SAMPLE_TAGS.copy(difficulty = Difficulty.EASY))

        assertEquals(Difficulty.MEDIUM, model.state.value.tags.difficulty)
    }

    @Test
    fun backFromPageKeepsReviewBadgeAndValues() {
        val model = viewModel()
        model.send(
            TaggingEvent.OpenPage(TagPage.LESSON),
            TaggingEvent.SelectDifficulty(Difficulty.HARD),
            TaggingEvent.ClosePage,
        )

        assertEquals(SAMPLE_TAGS, model.state.value.tags)
        assertEquals(setOf(InfoField.DIFFICULTY), model.state.value.review)
    }

    @Test
    fun unsavedDraftAndOpenPageSurviveRecreation() {
        viewModel().send(
            TaggingEvent.ToggleReason(MistakeReason.TIME),
            TaggingEvent.ToggleAskTeacher,
            TaggingEvent.OpenPage(TagPage.BOOK),
            TaggingEvent.SetTest("7B"),
        )

        val restored = viewModel().state.value

        assertEquals(TagPage.BOOK, restored.page)
        assertEquals("7B", restored.tags.test)
        assertEquals(MistakeReason.TIME, restored.tags.mistakeReason)
        assertTrue(restored.askTeacher)
        assertTrue(restored.dirty)
    }

    private fun lessonFirst() = TaggingViewModel(gateway, "q5", handle, startPage = TagPage.LESSON)

    @Test
    fun startPageOpensOnceTheQuestionIsLoaded() {
        gateway.info.value = SAMPLE_INFO
        val model = lessonFirst()

        assertEquals(LoadStatus.READY, model.state.value.status)
        assertEquals(TagPage.LESSON, model.state.value.page)
        assertEquals(SAMPLE_TAGS, model.state.value.tags)
        assertFalse(model.state.value.dirty)
    }

    @Test
    fun startPageIsNotForcedAgainAfterLeavingIt() {
        listOf(TaggingEvent.ClosePage, TaggingEvent.ConfirmPage).forEach { leave ->
            handle.remove<String>(DRAFT_KEY)
            lessonFirst().send(TaggingEvent.OpenPage(TagPage.LESSON), leave)
            val restored = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })

            val model = TaggingViewModel(gateway, "q5", restored, startPage = TagPage.LESSON)

            assertEquals(TagPage.INFO, model.state.value.page)
        }
    }

    @Test
    fun openStartPageAndItsChoicesSurviveRecreation() {
        lessonFirst().send(TaggingEvent.SelectDifficulty(Difficulty.HARD))

        val restored = lessonFirst().state.value

        assertEquals(TagPage.LESSON, restored.page)
        assertEquals(Difficulty.HARD, restored.tags.difficulty)
    }

    @Test
    fun revertingAChangeIsNotDirty() {
        val model = viewModel()
        model.send(TaggingEvent.ToggleReason(MistakeReason.TIME))
        assertTrue(model.state.value.dirty)

        model.send(TaggingEvent.ToggleReason(MistakeReason.TIME))

        assertFalse(model.state.value.dirty)
    }

    @Test
    fun lastBookIsNotForcedOnAnAlreadySavedQuestion() {
        gateway.info.value = QuestionInfo(isNew = false)

        assertEquals(
            null,
            viewModel()
                .state.value.tags.bookId,
        )
    }

    @Test
    fun repeatedSaveAndDeleteWhileWritingRunOnce() {
        val gate = CompletableDeferred<Unit>()
        gateway.gate = gate
        val model = viewModel()

        model.send(TaggingEvent.Save, TaggingEvent.Save, TaggingEvent.Delete)
        gate.complete(Unit)

        assertEquals(1, gateway.saved.size)
        assertEquals(0, gateway.deleted)
        assertTrue(model.state.value.finished)
    }

    @Test
    fun failedDeleteReportsErrorAndStaysOpen() {
        gateway.writeFails = true
        val model = viewModel()

        model.send(TaggingEvent.Delete)

        assertEquals(TaggingError.DELETE, model.state.value.error)
        assertFalse(model.state.value.finished)
        assertFalse(model.state.value.busy.writing)
    }

    @Test
    fun saveTrimsShortTexts() {
        val model = viewModel()
        model.send(
            TaggingEvent.OpenPage(TagPage.BOOK),
            TaggingEvent.SetQuestionNumber(" 9 "),
            TaggingEvent.ConfirmPage,
            TaggingEvent.Save,
        )

        assertEquals(
            "9",
            gateway.saved
                .single()
                .first.questionNumber,
        )
    }

    @Test
    fun duplicateBookNameIgnoresTurkishCase() {
        val books = listOf(BookOption("b1", "İlk Işık", null, lastUsed = false))

        assertTrue(isDuplicateBookName("ilk ışık", books))
        assertTrue(isDuplicateBookName("İLK IŞIK ", books))
        assertFalse(isNewBookName("   ", books))
        assertTrue(isNewBookName("İlk İşik", books))
    }

    @Test
    fun shortTopicListKeepsSelectedTopicWithinFourRows() {
        assertEquals(listOf("carpan", "uslu", "kare", "ucgen"), shortTopics(MATH_TOPICS, "ucgen").map { it.id })
        assertEquals(listOf("carpan", "uslu", "kare", "veri"), shortTopics(MATH_TOPICS, null).map { it.id })
    }
}
