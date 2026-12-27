package com.yanlisdefteri.app.ui.queue

import com.yanlisdefteri.app.capture.QueueItem
import com.yanlisdefteri.app.capture.QueueStatus
import com.yanlisdefteri.app.testing.FakeConnectivity
import com.yanlisdefteri.app.testing.FakeQueue
import com.yanlisdefteri.app.testing.queueItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineQueueViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun pending(
        questionId: String?,
        lessonChosen: Boolean = false,
    ) = queueItem("1", QueueStatus.LABEL_PENDING, questionId = questionId).copy(lessonChosen = lessonChosen)

    private fun labelQuestionId(vararg items: QueueItem): String? =
        runBlocking {
            val queue = FakeQueue(items.toList())
            OfflineQueueViewModel(queue, FakeConnectivity(false), Clock.systemUTC()).state.first { !it.loading }.labelQuestionId
        }

    @Test
    fun firstQuestionWithoutLessonIsLabelledNext() {
        assertEquals("8", labelQuestionId(pending("7", lessonChosen = true), pending("8"), pending("9")))
    }

    @Test
    fun firstPendingQuestionOpensWhenAllHaveALesson() {
        assertEquals("7", labelQuestionId(pending(null), pending("7", true), pending("8", true)))
    }

    @Test
    fun nothingToLabelWithoutAQuestion() {
        assertEquals(null, labelQuestionId(pending(null)))
        assertEquals(null, labelQuestionId())
    }

    @Test
    fun staleListIsDroppedAfterALongAbsence() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val queue = FakeQueue(listOf(pending("7")))
            val model = OfflineQueueViewModel(queue, FakeConnectivity(false), Clock.systemUTC())
            val first = launch { model.state.collect {} }
            runCurrent()
            assertEquals("7", model.state.value.labelQuestionId)
            first.cancel()

            advanceTimeBy(5_001)
            queue.items.value = listOf(pending("8"))

            assertEquals(true, model.state.value.loading)
            assertEquals(emptyList<QueueItem>(), model.state.value.pending)
            assertEquals(null, model.state.value.labelQuestionId)
            val second = launch { model.state.collect {} }
            runCurrent()
            assertEquals("8", model.state.value.labelQuestionId)
            second.cancel()
        }
}
