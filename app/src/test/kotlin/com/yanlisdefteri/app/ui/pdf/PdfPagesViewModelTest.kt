package com.yanlisdefteri.app.ui.pdf

import android.content.Context
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.pdf.PdfOpenException
import com.yanlisdefteri.app.pdf.PdfPageExporter
import com.yanlisdefteri.app.pdf.PdfProblem
import com.yanlisdefteri.app.testing.FakeIntake
import com.yanlisdefteri.app.testing.FakePdfFile
import com.yanlisdefteri.app.testing.FakePdfReader
import com.yanlisdefteri.data.db.PhotoSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class PdfPagesViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val file = FakePdfFile(12)
    private val reader = FakePdfReader(file)
    private val intake = FakeIntake()
    private val saved = SavedStateHandle()

    @Before
    fun setMain() = Dispatchers.setMain(dispatcher)

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun viewModel() =
        PdfPagesViewModel(
            saved,
            "content://test/deneme.pdf".toUri(),
            reader,
            PdfPageExporter(context.cacheDir, dispatcher),
            intake,
            CoroutineScope(dispatcher),
        )

    private fun leftovers(): List<File> = File(context.cacheDir, "pdf-import").walk().filter { it.isFile }.toList()

    @Test
    fun showsNameAndPageCount() {
        val state = viewModel().state.value

        assertEquals("deneme-3.pdf" to 12, state.name to state.pageCount)
        assertEquals(false, state.loading)
    }

    @Test
    fun eachOpenProblemIsKept() {
        PdfProblem.entries.forEach { problem ->
            reader.failure = PdfOpenException(problem)

            val model = viewModel()

            assertEquals(problem, model.state.value.problem)
            model.submit()
        }
        assertTrue(intake.calls.isEmpty())
    }

    @Test
    fun selectionTogglesAndSurvivesRecreation() {
        viewModel().apply {
            toggle(4)
            toggle(1)
            toggle(2)
            toggle(2)
        }

        assertEquals(setOf(1, 4), viewModel().state.value.selected)
    }

    @Test
    fun savedPagesBeyondTheDocumentAreDropped() {
        saved["pages"] = intArrayOf(1, 40)

        assertEquals(setOf(1), viewModel().state.value.selected)
    }

    @Test
    fun addsPagesInPageOrderThenDeletesFiles() {
        val model = viewModel()
        model.toggle(7)
        model.toggle(0)

        model.submit()

        assertEquals(listOf(0, 7), file.printed)
        assertEquals(
            listOf("page-1.jpg", "page-8.jpg"),
            intake.calls
                .single()
                .images
                .map { it.lastPathSegment },
        )
        assertTrue(
            intake.calls
                .single()
                .images
                .all { it.scheme == "file" },
        )
        assertEquals(
            listOf(true, true),
            intake.calls
                .single()
                .contents
                .map { it.isNotEmpty() },
        )
        assertTrue(leftovers().isEmpty())
        assertEquals(PdfImport.Finished(0), model.state.value.import)
        model.submit()

        model.onImportHandled()
        model.submit()

        assertEquals(1, intake.calls.size)
        assertTrue(
            model.state.value.selected
                .isEmpty(),
        )
    }

    @Test
    fun showsProgressAndIgnoresSecondTap() {
        file.printGate = CompletableDeferred()
        val model = viewModel()
        model.toggle(0)
        model.toggle(1)

        model.submit()
        model.submit()
        model.toggle(2)

        assertEquals(PdfImport.Preparing(1, 2), model.state.value.import)
        assertEquals(setOf(0, 1), model.state.value.selected)

        file.printGate?.complete(Unit)

        assertEquals(PhotoSource.PDF, intake.calls.single().source)
    }

    @Test
    fun leavingWhilePreparingAddsNothingAndClosesTheFile() {
        file.printGate = CompletableDeferred()
        val store = ViewModelStore()
        val model = viewModel()
        store.put("pdf", model)
        model.toggle(0)
        model.submit()

        store.clear()

        assertTrue(intake.calls.isEmpty())
        assertTrue(file.closed)
        assertTrue(leftovers().isEmpty())
    }

    @Test
    fun leavingWhileAddingStillFinishesAndCleansUp() {
        intake.gate = CompletableDeferred()
        val store = ViewModelStore()
        val model = viewModel()
        store.put("pdf", model)
        model.toggle(0)
        model.submit()

        store.clear()

        assertEquals(PdfImport.Adding, model.state.value.import)
        assertEquals(1, leftovers().size)

        intake.gate?.complete(Unit)

        assertEquals(PdfImport.Finished(0), model.state.value.import)
        assertTrue(leftovers().isEmpty())
    }

    @Test
    fun renderingFailureIsReportedAndLeavesNoFile() {
        file.printFailure = IOException("dolu")
        val model = viewModel()
        model.toggle(0)

        model.submit()

        assertEquals(PdfFailure.NOT_PREPARED, model.state.value.failure)
        assertEquals(PdfImport.Idle, model.state.value.import)
        assertTrue(leftovers().isEmpty())
    }

    @Test
    fun intakeFailureDeletesFiles() {
        intake.failure = IOException("dolu")
        val model = viewModel()
        model.toggle(0)

        model.submit()

        assertEquals(PdfFailure.NOT_PREPARED, model.state.value.failure)
        assertTrue(leftovers().isEmpty())
    }

    @Test
    fun unreadablePagesAreCountedOrReported() {
        intake.unreadable = 1
        val model = viewModel()
        model.toggle(0)
        model.toggle(1)

        model.submit()

        assertEquals(PdfImport.Finished(1), model.state.value.import)

        model.onImportHandled()
        model.toggle(0)
        model.submit()

        assertEquals(PdfFailure.ALL_UNREADABLE, model.state.value.failure)
    }

    @Test
    fun previewFailureGivesNull() =
        runTest {
            val model = viewModel()

            assertNotNull(model.preview(0, 100))

            file.previewFailure = IOException("bozuk sayfa")

            assertNull(model.preview(1, 100))
            assertNotNull(model.preview(0, 100))
        }

    @Test
    fun crashingProviderWhileOpeningBecomesAProblem() {
        reader.failure = NullPointerException()

        val state = viewModel().state.value

        assertEquals(PdfProblem.MISSING to false, state.problem to state.loading)
    }

    @Test
    fun crashingPreviewIsNull() =
        runTest {
            file.previewFailure = NullPointerException()

            assertNull(viewModel().preview(0, 100))
        }

    @Test
    fun crashingPrintAndAddAreReported() {
        file.printFailure = NullPointerException()
        val model = viewModel()
        model.toggle(0)
        model.submit()
        assertEquals(PdfFailure.NOT_PREPARED, model.state.value.failure)

        file.printFailure = null
        intake.failure = IllegalStateException()
        model.submit()
        assertEquals(PdfFailure.NOT_PREPARED to PdfImport.Idle, model.state.value.failure to model.state.value.import)
    }

    @Test
    fun checkedIntakeFailureIsReportedAndLeavesNoFile() {
        intake.failure = Exception("?")
        val model = viewModel()
        model.toggle(0)

        model.submit()

        assertEquals(PdfFailure.NOT_PREPARED to PdfImport.Idle, model.state.value.failure to model.state.value.import)
        assertTrue(leftovers().isEmpty())
    }
}
