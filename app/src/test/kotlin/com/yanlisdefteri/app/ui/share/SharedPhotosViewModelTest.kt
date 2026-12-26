package com.yanlisdefteri.app.ui.share

import android.database.sqlite.SQLiteFullException
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.share.ShareIntentParser
import com.yanlisdefteri.app.share.SharedContent
import com.yanlisdefteri.app.share.SharedInbox
import com.yanlisdefteri.app.testing.FakeIntake
import com.yanlisdefteri.app.testing.inboxWith
import com.yanlisdefteri.app.testing.offer
import com.yanlisdefteri.app.testing.sharedUris
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class SharedPhotosViewModelTest {
    private val inbox = inboxWith(SharedContent.Images(sharedUris(2)))
    private val intake = FakeIntake()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val saved = SavedStateHandle()

    private fun viewModel(source: SharedInbox = inbox): SharedPhotosViewModel {
        val scope = CoroutineScope(Dispatchers.Main)
        return SharedPhotosViewModel(source, intake, scope, saved).also { scope.launch { it.takeShared() } }
    }

    private fun recreated() = viewModel(SharedInbox(ShareIntentParser("com.yanlisdefteri.app") { null }))

    @Test
    fun pendingShareSurvivesRecreationWithAnEmptyInbox() {
        intake.failure = IOException("disk")
        val first = viewModel(inboxWith(SharedContent.Images(sharedUris(2), "WhatsApp")))
        first.onSubjectSelected(Subject.SCIENCE)
        first.onImport()
        intake.failure = null

        val state = recreated().state.value

        assertEquals(sharedUris(2), state.uris)
        assertEquals("WhatsApp", state.sourceName)
        assertEquals(Subject.SCIENCE, state.subject)
        assertEquals(ImportError.SAVE_FAILED, state.error)
    }

    @Test
    fun aShareAfterAFailureAndRecreationKeepsAllPhotos() {
        intake.failure = IOException("disk")
        viewModel().onImport()
        val later = Uri.parse("content://baska.uygulama/foto/9")
        val restored = viewModel(inboxWith(SharedContent.Images(listOf(later))))

        assertEquals(sharedUris(2) + later, restored.state.value.uris)
        assertEquals(ImportError.SAVE_FAILED, restored.state.value.error)
        assertEquals(sharedUris(2) + later, recreated().state.value.uris)
    }

    @Test
    fun theUnreadableWarningSurvivesRecreation() {
        intake.failure = SecurityException()
        viewModel().onImport()

        val restored = viewModel(inboxWith(SharedContent.Images(sharedUris(3))))

        assertEquals(2, restored.state.value.lostUnreadable)
        assertNull(restored.state.value.error)
        assertNull(recreated().state.value.error)
    }

    @Test
    fun aRetryForgetsTheSavedError() {
        intake.failure = IOException("disk")
        val viewModel = viewModel()
        viewModel.onImport()
        intake.failure = null
        intake.gate = CompletableDeferred()

        viewModel.onImport()

        assertNull(recreated().state.value.error)
    }

    @Test
    fun aSecondTapAfterSuccessAddsNothing() {
        val viewModel = viewModel()
        viewModel.onImport()

        viewModel.onImport()
        viewModel.onImportHandled()
        viewModel.onImport()

        assertEquals(1, intake.calls.size)
        assertEquals(sharedUris(2), viewModel.state.value.uris)
        assertTrue(viewModel.state.value.imported)
    }

    @Test
    fun aNewShareAfterSuccessCanBeImported() {
        val viewModel = viewModel()
        viewModel.onImport()
        inbox.offer(SharedContent.Images(sharedUris(3)))

        assertFalse(viewModel.state.value.imported)
        viewModel.onImport()

        assertEquals(2, intake.calls.size)
    }

    @Test
    fun importedShareIsNotRestored() {
        viewModel().onImport()

        assertEquals(emptyList<Uri>(), recreated().state.value.uris)
    }

    @Test
    fun aNewShareReplacesTheSavedOne() {
        viewModel()

        inbox.offer(SharedContent.Images(sharedUris(3)))

        assertEquals(sharedUris(3), recreated().state.value.uris)
    }

    @Test
    fun aShareArrivingDuringImportStaysSaved() {
        intake.gate = CompletableDeferred()
        val first = viewModel()
        first.onImport()
        inbox.offer(SharedContent.Images(sharedUris(3)))
        intake.gate?.complete(Unit)

        assertEquals(sharedUris(3), recreated().state.value.uris)
    }

    @Test
    fun restoredShareIsImportedUnderTheSameRequestKey() {
        intake.gate = CompletableDeferred()
        viewModel().onImport()

        recreated().onImport()

        val (first, second) = intake.calls.map { it.requestKey }
        assertNotNull(first)
        assertEquals(first, second)
    }

    @Test
    fun restoredShareWithoutPermissionIsReportedAsUnreadable() {
        viewModel()
        intake.failure = SecurityException()
        val restored = recreated()

        restored.onImport()

        assertEquals(ImportError.ALL_UNREADABLE, restored.state.value.error)
    }

    @Test
    fun takingContentConsumesItAndNewShareResetsChoice() {
        val viewModel = viewModel()
        assertNull(inbox.content.value)
        viewModel.onSubjectSelected(Subject.SCIENCE)

        inbox.offer(SharedContent.Images(sharedUris(3)))

        assertEquals(3, viewModel.state.value.uris.size)
        assertNull(viewModel.state.value.subject)
    }

    @Test
    fun shareArrivingDuringImportIsShownInsteadOfLeaving() {
        intake.gate = CompletableDeferred()
        val viewModel = viewModel()
        viewModel.onImport()

        inbox.offer(SharedContent.Images(sharedUris(3)))
        assertEquals(2, viewModel.state.value.uris.size)
        intake.gate?.complete(Unit)

        assertEquals(3, viewModel.state.value.uris.size)
        assertNull(viewModel.state.value.finished)
    }

    @Test
    fun databaseFailureIsReported() {
        intake.failure = SQLiteFullException()
        val viewModel = viewModel()

        viewModel.onImport()

        assertEquals(ImportError.SAVE_FAILED, viewModel.state.value.error)
    }

    @Test
    fun lostPermissionIsReportedAsUnreadable() {
        intake.failure = SecurityException()
        val viewModel = viewModel()

        viewModel.onImport()

        assertEquals(ImportError.ALL_UNREADABLE, viewModel.state.value.error)
    }

    @Test
    fun handledResultIsNotRepeated() {
        val viewModel = viewModel()
        viewModel.onImport()
        assertEquals(
            2,
            viewModel.state.value.finished
                ?.photoIds
                ?.size,
        )

        viewModel.onImportHandled()

        assertNull(viewModel.state.value.finished)
    }

    @Test
    fun anyOtherFailureIsReportedAndCanBeRetried() {
        val viewModel = viewModel()
        listOf(IOException("dolu"), IllegalStateException("db"), IllegalArgumentException(), Exception("?")).forEach {
            intake.failure = it

            viewModel.onImport()

            assertEquals(ImportError.SAVE_FAILED, viewModel.state.value.error)
            assertEquals(false, viewModel.state.value.importing)
        }
    }

    private fun failThenShare(
        failure: Exception,
        next: Int,
    ): SharedPhotosViewModel {
        intake.gate = CompletableDeferred()
        val viewModel = viewModel()
        viewModel.onSubjectSelected(Subject.SCIENCE)
        viewModel.onImport()
        inbox.offer(SharedContent.Images(sharedUris(next)))
        intake.failure = failure
        intake.gate?.complete(Unit)
        return viewModel
    }

    @Test
    fun aShareDuringAFailingImportIsAddedToTheOldPhotos() {
        val state = failThenShare(IOException("disk"), next = 3).state.value

        assertEquals(ImportError.SAVE_FAILED, state.error)
        assertEquals(sharedUris(3), state.uris)
        assertEquals(Subject.SCIENCE, state.subject)
        assertEquals(0, state.lostUnreadable)
    }

    @Test
    fun aShareAfterAFailureKeepsTheOldOnesFirst() {
        intake.failure = IOException("disk")
        val viewModel = viewModel()
        viewModel.onImport()
        val later = listOf(Uri.parse("content://baska.uygulama/foto/9"), sharedUris(1).single())

        inbox.offer(SharedContent.Images(later))

        assertEquals(sharedUris(2) + later.first(), viewModel.state.value.uris)
        assertEquals(ImportError.SAVE_FAILED, viewModel.state.value.error)
    }

    @Test
    fun unreadablePhotosAreNotCarriedOverButCounted() {
        val viewModel = failThenShare(SecurityException(), next = 3)

        assertEquals(sharedUris(3), viewModel.state.value.uris)
        assertNull(viewModel.state.value.error)
        assertEquals(2, viewModel.state.value.lostUnreadable)

        intake.failure = null
        intake.gate = null
        viewModel.onImport()

        assertEquals(0, viewModel.state.value.lostUnreadable)
    }
}
