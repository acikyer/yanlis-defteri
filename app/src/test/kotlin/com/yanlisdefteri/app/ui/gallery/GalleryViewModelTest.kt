package com.yanlisdefteri.app.ui.gallery

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.FakeGallery
import com.yanlisdefteri.app.testing.FakeIntake
import com.yanlisdefteri.app.testing.FakeSharpness
import com.yanlisdefteri.app.testing.fakeUri
import com.yanlisdefteri.data.db.PhotoSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class GalleryViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val gallery = FakeGallery(listOf(3L, 2L, 1L))
    private val sharpness = FakeSharpness()
    private val intake = FakeIntake()
    private val saved = SavedStateHandle()

    @Before
    fun setMain() = Dispatchers.setMain(dispatcher)

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun viewModel() = GalleryViewModel(saved, gallery, sharpness, intake, CoroutineScope(dispatcher))

    private fun granted() = viewModel().apply { onAccessChanged(GalleryAccess.FULL) }

    @Test
    fun loadsPhotosInGalleryOrder() {
        val model = granted()

        assertEquals(
            listOf(3L, 2L, 1L),
            model.state.value.items
                .map { it.key },
        )
        assertFalse(model.state.value.loading)
    }

    @Test
    fun selectionNumbersFollowOrderAndRenumberAfterRemoval() {
        val model = granted()
        listOf(1L, 3L, 2L).forEach(model::toggle)

        assertEquals(mapOf(1L to 1, 3L to 2, 2L to 3), model.state.value.numbers)

        model.toggle(3L)

        assertEquals(mapOf(1L to 1, 2L to 2), model.state.value.numbers)
    }

    @Test
    fun selectionSurvivesRecreationAsNumbersOnly() {
        granted().apply {
            toggle(2L)
            onPicked(listOf(fakeUri(77)))
            toggle(1L)
        }

        val restored = granted()

        assertEquals(listOf(2L, -1L, 1L), restored.state.value.selection)
        assertEquals(
            listOf(fakeUri(77)),
            restored.state.value.picked
                .map { it.uri },
        )
        assertEquals(listOf(2L, -1L, 1L), saved.get<LongArray>("selection")?.toList())
    }

    @Test
    fun thousandsOfPhotosCanBeSelected() {
        gallery.ids = (5000L downTo 1L).toList()
        val model = granted()

        gallery.ids.forEach(model::toggle)

        assertEquals(5000, saved.get<LongArray>("selection")?.size)
    }

    @Test
    fun deletedPhotoLeavesSelectionWhenGalleryChanges() {
        val model = granted()
        model.toggle(3L)
        model.toggle(2L)

        gallery.ids = listOf(4L, 2L, 1L)
        gallery.changed.tryEmit(Unit)

        assertEquals(
            listOf(4L, 2L, 1L),
            model.state.value.items
                .map { it.key },
        )
        assertEquals(listOf(2L), model.state.value.selection)
    }

    @Test
    fun losingAccessKeepsOnlySystemPickerChoices() {
        val model = granted()
        model.toggle(3L)
        model.onPicked(listOf(fakeUri(50)))

        model.onAccessChanged(GalleryAccess.NONE)

        assertEquals(listOf(-1L), model.state.value.selection)
        assertTrue(
            model.state.value.photos
                .isEmpty(),
        )
    }

    @Test
    fun pickingTheSameImageTwiceSelectsItOnce() {
        val model = viewModel()

        model.onPicked(listOf(fakeUri(50), fakeUri(51)))
        model.onPicked(listOf(fakeUri(50)))
        model.onPicked(emptyList())

        assertEquals(listOf(-1L, -2L), model.state.value.selection)
        assertEquals(2, model.state.value.picked.size)
    }

    @Test
    fun loadFailureIsShownAndRetryRecovers() {
        gallery.failure = IOException("okunamadı")
        val model = granted()

        assertTrue(model.state.value.loadFailed)

        gallery.failure = null
        model.reload()

        assertFalse(model.state.value.loadFailed)
        assertEquals(3, model.state.value.items.size)
    }

    @Test
    fun revokedPermissionDuringQueryIsShownAsFailure() {
        gallery.failure = SecurityException("izin")

        assertTrue(granted().state.value.loadFailed)
    }

    @Test
    fun measuresAtMostTwoAtOnceAndCancelsDeselected() {
        sharpness.hold = true
        val model = granted()
        listOf(1L, 2L, 3L).forEach(model::toggle)

        assertEquals(listOf(fakeUri(1), fakeUri(2)), sharpness.started)
        assertTrue(model.state.value.measuring)

        model.toggle(1L)

        assertEquals(listOf(fakeUri(1)), sharpness.cancelled)
        assertEquals(fakeUri(3), sharpness.started.last())

        sharpness.blurry += fakeUri(2)
        sharpness.release(fakeUri(2))
        sharpness.release(fakeUri(3))

        assertFalse(model.state.value.measuring)
        assertEquals(1, model.state.value.blurryCount)
        assertEquals(2, sharpness.peak)
    }

    @Test
    fun unreadablePhotoIsNotCountedAsBlurry() {
        sharpness.unreadable += fakeUri(1)
        val model = granted()

        model.toggle(1L)

        assertFalse(model.state.value.measuring)
        assertEquals(0, model.state.value.blurryCount)
    }

    @Test
    fun submitsInSelectionOrderOnceEvenWhenTappedTwice() {
        intake.gate = CompletableDeferred()
        val model = granted()
        model.toggle(1L)
        model.toggle(3L)

        model.submit()
        model.submit()
        model.toggle(2L)

        assertEquals(listOf(listOf(fakeUri(1), fakeUri(3))), intake.calls.map { it.images })
        assertEquals(PhotoSource.GALLERY, intake.calls.single().source)
        assertTrue(model.state.value.importing)
        assertEquals(listOf(1L, 3L), model.state.value.selection)

        intake.gate?.complete(Unit)

        assertEquals(0, model.state.value.finishedUnreadable)
        model.submit()

        model.onImportHandled()
        model.submit()

        assertEquals(1, intake.calls.size)

        assertTrue(
            model.state.value.selection
                .isEmpty(),
        )
        assertFalse(model.state.value.importing)
    }

    @Test
    fun emptySelectionIsNotSubmitted() {
        granted().submit()

        assertTrue(intake.calls.isEmpty())
    }

    @Test
    fun partlyUnreadableImportFinishesWithCount() {
        intake.unreadable = 1
        val model = granted()
        model.toggle(1L)
        model.toggle(2L)

        model.submit()

        assertEquals(1, model.state.value.finishedUnreadable)
    }

    @Test
    fun fullyUnreadableImportStaysAndKeepsSelection() {
        intake.unreadable = 1
        val model = granted()
        model.toggle(1L)

        model.submit()

        assertEquals(GalleryFailure.ALL_UNREADABLE, model.state.value.failure)
        assertEquals(null, model.state.value.finishedUnreadable)
        assertEquals(listOf(1L), model.state.value.selection)
        assertFalse(model.state.value.importing)
    }

    @Test
    fun failedImportCanBeRetried() {
        intake.failure = IOException("dolu")
        val model = granted()
        model.toggle(1L)

        model.submit()

        assertEquals(GalleryFailure.NOT_SAVED, model.state.value.failure)

        intake.failure = null
        model.submit()

        assertEquals(null, model.state.value.failure)
        assertEquals(0, model.state.value.finishedUnreadable)
    }

    @Test
    fun anyOtherImportFailureIsShownInsteadOfCrashing() {
        val model = granted()
        model.toggle(1L)
        listOf(IllegalStateException("db"), IllegalArgumentException(), Exception("?")).forEach {
            intake.failure = it

            model.submit()

            assertEquals(GalleryFailure.NOT_SAVED, model.state.value.failure)
            assertFalse(model.state.value.importing)
        }
    }
}
