package com.yanlisdefteri.app.ui.tagging

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import com.yanlisdefteri.core.model.MistakeReason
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
import java.io.FileNotFoundException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class TaggingSaveRulesTest {
    private val gateway = FakeTaggingGateway()
    private val handle = SavedStateHandle()
    private val camera = SolutionSource.CameraFile("/tmp/cozum.jpg")

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = TaggingViewModel(gateway, "q5", handle)

    private fun TaggingViewModel.send(vararg events: TaggingEvent) = events.forEach(::onEvent)

    @Test
    fun savingWhileLabelIsPendingWritesOnlyTouchedFields() {
        gateway.info.value = QuestionInfo(labelPending = true)
        val gate = CompletableDeferred<Unit>()
        gateway.gate = gate
        val model = viewModel()
        model.send(TaggingEvent.ToggleReason(MistakeReason.TIME), TaggingEvent.Save)

        gateway.info.value = SAMPLE_INFO
        gate.complete(Unit)

        assertEquals(setOf(InfoField.MISTAKE_REASON), gateway.savedFields.single())
        assertEquals(SAMPLE_TAGS.copy(mistakeReason = MistakeReason.TIME), gateway.info.value?.tags)
    }

    @Test
    fun prefilledBookAndTestCountAsTouched() {
        gateway.info.value = QuestionInfo(isNew = true)

        viewModel().send(TaggingEvent.Save)

        assertEquals(setOf(InfoField.BOOK, InfoField.TEST), gateway.savedFields.single())
    }

    @Test
    fun editingAnOldQuestionWithoutTouchingItsBookKeepsTheLastOne() {
        viewModel().send(TaggingEvent.ToggleReason(MistakeReason.TIME), TaggingEvent.Save)

        assertEquals(LastBookAndTest("b2", "14"), gateway.last)
    }

    @Test
    fun changingSubjectAlsoWritesTheDroppedTopic() {
        viewModel().send(
            TaggingEvent.OpenPage(TagPage.LESSON),
            TaggingEvent.SelectSubject(Subject.SCIENCE),
            TaggingEvent.ConfirmPage,
            TaggingEvent.Save,
        )

        assertTrue(InfoField.TOPIC in gateway.savedFields.single())
        assertEquals(
            null,
            gateway.info.value
                ?.tags
                ?.topicId,
        )
    }

    @Test
    fun returningToTheFirstSubjectBringsItsTopicBack() {
        val model = viewModel()

        model.send(
            TaggingEvent.OpenPage(TagPage.LESSON),
            TaggingEvent.SelectSubject(Subject.SCIENCE),
            TaggingEvent.SelectSubject(Subject.TURKISH),
            TaggingEvent.SelectSubject(Subject.MATH),
        )

        assertEquals("ucgen", model.state.value.tags.topicId)
    }

    @Test
    fun tappingTheSelectedSubjectTouchesIt() {
        gateway.info.value = SAMPLE_INFO.copy(needsReview = setOf(InfoField.SUBJECT))
        val model = viewModel()

        model.send(TaggingEvent.OpenPage(TagPage.LESSON), TaggingEvent.SelectSubject(Subject.MATH))

        assertTrue(
            model.state.value.review
                .isEmpty(),
        )
        assertTrue(InfoField.SUBJECT in model.state.value.touched)
    }

    @Test
    fun editsAreIgnoredWhileSaving() {
        gateway.gate = CompletableDeferred()
        val model = viewModel()

        model.send(TaggingEvent.Save, TaggingEvent.ToggleReason(MistakeReason.TIME), TaggingEvent.OpenPage(TagPage.BOOK))

        assertEquals(null, model.state.value.tags.mistakeReason)
        assertEquals(TagPage.INFO, model.state.value.page)
    }

    @Test
    fun unloadedQuestionStillKnowsThereIsUnsavedInput() {
        viewModel().send(TaggingEvent.ToggleReason(MistakeReason.TIME))
        gateway.loadFails = true

        val state = viewModel().state.value

        assertEquals(LoadStatus.FAILED, state.status)
        assertTrue(state.dirty)
    }

    @Test
    fun newBookDialogStaysWhileTheBookIsBeingAdded() {
        gateway.gate = CompletableDeferred()
        val model = viewModel()

        model.send(TaggingEvent.SetNewBookName("Deneme"), TaggingEvent.AddBook, TaggingEvent.SetNewBookName(null))

        assertEquals("Deneme", model.state.value.newBookName)
    }

    @Test
    fun failedSolutionStaysPendingAndRetryUsesTheSameSource() {
        gateway.writeFails = true
        val model = viewModel()
        model.send(TaggingEvent.AttachSolution(camera))
        assertEquals(TaggingError.SOLUTION, model.state.value.solutionError)
        assertTrue(model.state.value.dirty)

        gateway.writeFails = false
        model.send(TaggingEvent.RetrySolution)

        assertEquals(listOf(camera), gateway.attached)
        assertEquals(null, model.state.value.solutionError)
        assertFalse(model.state.value.dirty)
    }

    @Test
    fun pendingSolutionResumesAfterRecreationExactlyOnce() {
        gateway.gate = CompletableDeferred()
        viewModel().send(TaggingEvent.AttachSolution(camera))
        val gate = CompletableDeferred<Unit>()
        gateway.gate = gate

        val restored = viewModel()
        // Gezinme kaydı silinmeden süreç öldüyse aynı yol ikinci kez gelir.
        restored.send(TaggingEvent.AttachSolution(camera))
        gate.complete(Unit)

        assertEquals(listOf(camera), gateway.attached)
        assertEquals(null, handle.pendingSolution())
    }

    @Test
    fun newerSolutionWaitsForTheOneBeingWritten() {
        val gate = CompletableDeferred<Unit>()
        gateway.gate = gate
        val model = viewModel()
        val second = SolutionSource.CameraFile("/tmp/yeni.jpg")

        model.send(TaggingEvent.AttachSolution(camera), TaggingEvent.AttachSolution(second))
        assertTrue(model.state.value.busy.solution)
        gate.complete(Unit)

        assertEquals(listOf(camera, second), gateway.attached)
        assertFalse(model.state.value.busy.solution)
        assertEquals(null, handle.pendingSolution())
    }

    @Test
    fun unreadableGalleryPhotoIsExplainedAndCanBeDropped() {
        val source = SolutionSource.Gallery(Uri.parse(PICKED_URI))
        listOf(SecurityException("izin yok"), FileNotFoundException("yok")).forEach { cause ->
            gateway.attachError = cause
            val model = viewModel()
            model.send(TaggingEvent.AttachSolution(source))
            assertEquals(TaggingError.GALLERY, model.state.value.solutionError)

            model.send(TaggingEvent.DropSolution)

            assertEquals(null, model.state.value.solutionError)
            assertEquals(null, handle.pendingSolution())
        }
    }

    @Test
    fun failedRemovalHasItsOwnMessage() {
        gateway.writeFails = true
        val model = viewModel()

        model.send(TaggingEvent.RemoveSolution)

        assertEquals(TaggingError.SOLUTION_REMOVE, model.state.value.error)
        assertEquals(null, model.state.value.solutionError)
    }

    @Test
    fun brokenPhotoHasItsOwnReason() {
        gateway.attachError = BrokenImageException()
        val model = viewModel()

        model.send(TaggingEvent.AttachSolution(camera))

        assertEquals(TaggingError.BROKEN_PHOTO, model.state.value.solutionError)
    }

    @Test
    fun saveRetriesTheFailedSolutionBeforeClosing() {
        gateway.attachError = FileNotFoundException("yok")
        val model = viewModel()
        model.send(TaggingEvent.AttachSolution(camera))
        gateway.attachError = null

        model.send(TaggingEvent.Save)

        assertEquals(listOf(camera), gateway.attached)
        assertEquals(1, gateway.saved.size)
        assertTrue(model.state.value.finished)
        assertEquals(null, handle.pendingSolution())
    }

    @Test
    fun saveStaysOpenWithTheErrorWhenTheSolutionStillFails() {
        gateway.attachError = BrokenImageException()
        val model = viewModel()
        model.send(TaggingEvent.AttachSolution(camera))

        model.send(TaggingEvent.ToggleReason(MistakeReason.TIME), TaggingEvent.Save)

        val state = model.state.value
        assertFalse(state.finished)
        assertFalse(state.busy.writing)
        assertEquals(TaggingError.BROKEN_PHOTO, state.solutionError)
        assertEquals(MistakeReason.TIME, state.tags.mistakeReason)
        assertEquals(camera, handle.pendingSolution())
    }

    @Test
    fun savePressedWhileAttachingLosesNothing() {
        val gate = CompletableDeferred<Unit>()
        gateway.gate = gate
        val model = viewModel()

        model.send(TaggingEvent.AttachSolution(camera), TaggingEvent.Save)
        assertFalse(model.state.value.finished)
        gate.complete(Unit)

        assertEquals(listOf(camera), gateway.attached)
        model.send(TaggingEvent.Save)
        assertTrue(model.state.value.finished)
    }

    @Test
    fun restoredSolutionWhoseFileWasAlreadyAddedIsClearedSilently() {
        gateway.info.value = SAMPLE_INFO.copy(solutionPath = "/tmp/eklenen.jpg")
        gateway.missingFiles += camera.path
        handle[SOLUTION_KEY] = camera.encode()
        handle[SOLUTION_BEFORE_KEY] = ""

        val model = viewModel()

        assertEquals(null, model.state.value.solutionError)
        assertEquals(null, handle.pendingSolution())
        assertFalse(model.state.value.dirty)
    }

    @Test
    fun replacementLostWithTheProcessIsNotMistakenForTheOldSolution() {
        gateway.info.value = SAMPLE_INFO.copy(solutionPath = "/tmp/eski.jpg")
        gateway.gate = CompletableDeferred()
        viewModel().send(TaggingEvent.AttachSolution(camera))
        gateway.gate = null
        gateway.missingFiles += camera.path

        val restored = viewModel()

        assertEquals(TaggingError.PHOTO_MISSING, restored.state.value.solutionError)
        assertEquals(camera, handle.pendingSolution())
    }

    @Test
    fun newerPhotoForgetsTheSolutionSeenByTheFailedOne() {
        gateway.info.value = SAMPLE_INFO.copy(solutionPath = "/tmp/eski.jpg")
        gateway.writeFails = true
        val model = viewModel()
        model.send(TaggingEvent.AttachSolution(camera))
        gateway.info.value = SAMPLE_INFO.copy(solutionPath = "/tmp/ara.jpg")

        model.send(TaggingEvent.AttachSolution(SolutionSource.CameraFile("/tmp/yeni.jpg")))

        assertEquals("/tmp/ara.jpg", handle.get<String>(SOLUTION_BEFORE_KEY))
    }

    @Test
    fun failedSaveKeepsTheScreenOpenWithTheError() {
        gateway.writeFails = true
        val model = viewModel()

        model.send(TaggingEvent.Save)

        assertEquals(TaggingError.SAVE, model.state.value.error)
        assertFalse(model.state.value.finished)
    }

    @Test
    fun restoredSolutionWithoutItsFileAsksForANewPhoto() {
        gateway.missingFiles += camera.path
        handle[SOLUTION_KEY] = camera.encode()

        val model = viewModel()

        assertEquals(TaggingError.PHOTO_MISSING, model.state.value.solutionError)
        model.send(TaggingEvent.DropSolution)
        assertEquals(null, handle.pendingSolution())
    }
}
