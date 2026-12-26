package com.yanlisdefteri.app.ui.notebook

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.FakeNotebookSource
import com.yanlisdefteri.app.testing.TEST_CLOCK
import com.yanlisdefteri.app.testing.TODAY
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class NotebookViewModelTest {
    private val source = FakeNotebookSource()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.model(handle: SavedStateHandle = SavedStateHandle()): NotebookViewModel {
        val model = NotebookViewModel(handle, source, TEST_CLOCK)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect {} }
        return model
    }

    private fun NotebookViewModel.ready() = state.value as NotebookUiState.Ready

    @Test
    fun routeParametersBecomeTheInitialFilter() =
        runTest {
            val handle =
                SavedStateHandle(mapOf("bookName" to "Yeni nesil deneme", "testName" to "Deneme 3", "topicId" to "Basınç"))

            val ready = model(handle).ready()

            assertEquals(
                NotebookFilter(topicIds = setOf("Basınç"), bookName = "Yeni nesil deneme", testName = "Deneme 3"),
                ready.filter,
            )
            assertEquals(listOf(3L), ready.visible.map { it.id })
            assertEquals(TODAY, ready.today)
        }

    @Test
    fun filterAndSelectionAreRestoredFromSavedState() =
        runTest {
            val handle = SavedStateHandle(mapOf("topicId" to "Basınç"))
            val first = model(handle)
            first.setFilter(NotebookFilter(subject = Subject.MATH))
            first.toggleSelection(2)

            val second = model(handle)

            assertEquals(NotebookFilter(subject = Subject.MATH), second.ready().filter)
            assertEquals(listOf(2L), second.ready().selection)
        }

    @Test
    fun selectionKeepsOrderSurvivesFilterAndDropsDeletedIds() =
        runTest {
            val model = model()
            model.toggleSelection(3)
            model.toggleSelection(1)
            model.setFilter(NotebookFilter(subject = Subject.MATH))
            assertEquals(listOf(3L, 1L), model.ready().selection)

            model.selectAll()
            assertEquals(listOf(3L, 1L, 2L), model.ready().selection)

            source.data.value = source.data.value.filter { it.id != 3L }
            assertEquals(listOf(1L, 2L), model.ready().selection)

            model.toggleSelection(1)
            assertEquals(listOf(2L), model.ready().selection)
            model.clearSelection()
            assertEquals(emptyList<Long>(), model.ready().selection)
        }

    @Test
    fun readErrorIsShownAndRetryReconnects() =
        runTest {
            source.failReads = true
            val model = model()
            assertEquals(NotebookUiState.Failed, model.state.value)

            source.failReads = false
            model.retry()

            assertEquals(4, model.ready().all.size)
        }

    @Test
    fun tagsAreAppliedOnceAndSelectionCleared() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            source.gate = gate
            val model = model()
            model.toggleSelection(1)
            model.toggleSelection(2)
            val patch = TagPatch(bookName = "Yeni")

            model.applyTags(patch)
            model.applyTags(patch)
            assertEquals(BulkStatus.SAVING, model.bulk.value)
            model.resetBulk()
            assertEquals(BulkStatus.SAVING, model.bulk.value)
            gate.complete(Unit)

            assertEquals(listOf(setOf(1L, 2L) to patch), source.applied)
            assertEquals(BulkStatus.DONE, model.bulk.value)
            assertEquals(2, model.ready().updatedCount)
            assertEquals(emptyList<Long>(), model.ready().selection)
            model.dismissNotice()
            assertEquals(null, model.ready().updatedCount)
        }

    @Test
    fun failedWriteKeepsSelection() =
        runTest {
            source.failWrites = true
            val model = model()
            model.toggleSelection(1)

            model.applyTags(TagPatch(bookName = "Yeni"))

            assertEquals(BulkStatus.FAILED, model.bulk.value)
            assertEquals(listOf(1L), model.ready().selection)
        }

    @Test
    fun emptyPatchOrEmptySelectionWritesNothing() =
        runTest {
            val model = model()
            model.applyTags(TagPatch(bookName = "Yeni"))
            model.toggleSelection(1)
            model.applyTags(TagPatch())

            assertEquals(emptyList<Pair<Set<Long>, TagPatch>>(), source.applied)
        }

    @Test
    fun teacherListMarksAskedAndUndoes() =
        runTest {
            val model = TeacherListViewModel(SavedStateHandle(), source, TEST_CLOCK)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect {} }

            fun ready() = model.state.value as TeacherUiState.Ready
            assertEquals(listOf(1L, 3L), ready().questions.map { it.id })

            model.markAsked(1)
            assertEquals(listOf(3L), ready().questions.map { it.id })
            assertEquals(1L, ready().undoId)

            model.undo()
            assertEquals(listOf(1L, 3L), ready().questions.map { it.id })
            assertEquals(null, ready().undoId)

            source.failWrites = true
            model.markAsked(1)
            assertEquals(true, ready().writeFailed)
            assertEquals(null, ready().undoId)
            model.dismissError()
            assertEquals(false, ready().writeFailed)
        }

    @Test
    fun selectionAddedWhileSavingSurvivesTheWrite() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            source.gate = gate
            val model = model()
            model.toggleSelection(1)
            model.applyTags(TagPatch(bookName = "Yeni"))
            model.toggleSelection(3)

            gate.complete(Unit)

            assertEquals(listOf(3L), model.ready().selection)
            assertEquals(1, model.ready().updatedCount)
        }

    @Test
    fun resubscribingKeepsTheLastContentWhileTheSourceIsSlow() =
        runTest {
            val slow = slowSource(source)
            val notebook = NotebookViewModel(SavedStateHandle(), slow, TEST_CLOCK)
            val teacher = TeacherListViewModel(SavedStateHandle(), slow, TEST_CLOCK)

            assertNoLoadingOnResubscribe(notebook.state, NotebookUiState.Loading)
            assertNoLoadingOnResubscribe(teacher.state, TeacherUiState.Loading)
        }

    private fun <T> TestScope.assertNoLoadingOnResubscribe(
        state: StateFlow<T>,
        loading: T,
    ) {
        val first = backgroundScope.launch { state.collect {} }
        advanceTimeBy(2_000)
        val ready = state.value
        assertNotEquals(loading, ready)
        first.cancel()
        advanceTimeBy(6_000)

        val seen = mutableListOf<T>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { state.collect { seen.add(it) } }
        advanceTimeBy(2_000)

        assertEquals(listOf(ready), seen)
    }

    private fun slowSource(base: NotebookSource) =
        object : NotebookSource by base {
            override val questions =
                flow {
                    delay(1_000)
                    emitAll(base.questions)
                }
        }
}
