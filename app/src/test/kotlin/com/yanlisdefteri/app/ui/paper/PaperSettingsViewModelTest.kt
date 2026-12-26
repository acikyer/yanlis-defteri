package com.yanlisdefteri.app.ui.paper

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import com.yanlisdefteri.app.paper.PaperSettings
import com.yanlisdefteri.app.testing.FakeSettingsStore
import com.yanlisdefteri.app.testing.PaperFixture
import com.yanlisdefteri.app.testing.syntheticImage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PaperSettingsViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val source = Uri.parse("content://test/logo")

    @Test
    fun cancelledEditingDeletesTheImportedLogo() =
        runTest {
            val fixture = PaperFixture()
            val logo = syntheticImage("L")
            fixture.store.nextLogo = logo
            val model = PaperSettingsViewModel(fixture.dependencies)
            model.pickLogo(source)

            model.onCleared()

            assertFalse(logo.exists())
        }

    @Test
    fun onlyTheLastPickedLogoRemains() =
        runTest {
            val fixture = PaperFixture()
            val first = syntheticImage("1")
            val second = syntheticImage("2")
            val model = PaperSettingsViewModel(fixture.dependencies)
            fixture.store.nextLogo = first
            model.pickLogo(source)
            fixture.store.nextLogo = second
            model.pickLogo(source)

            assertFalse(first.exists())
            model.save()
            model.onCleared()
            assertTrue(second.exists())
            assertEquals(second, fixture.store.settings.value.logo)
        }

    @Test
    fun saveWaitsForTheRunningImport() =
        runTest {
            val fixture = PaperFixture()
            val gate = CompletableDeferred<Unit>()
            fixture.store.importGate = gate
            val model = PaperSettingsViewModel(fixture.dependencies)
            model.pickLogo(source)

            model.save()

            assertEquals(0, fixture.store.saveCount)
            assertTrue(model.state.value.importingLogo)
            model.removeLogo()
            gate.complete(Unit)
            assertFalse(model.state.value.importingLogo)
            assertNull(
                model.state.value.settings
                    ?.logo,
            )
        }

    @Test
    fun failedSaveCanBeRetriedAndStillCleansTheLogo() =
        runTest {
            val fixture = PaperFixture()
            val logo = syntheticImage("L")
            fixture.store.nextLogo = logo
            fixture.store.failing = true
            val model = PaperSettingsViewModel(fixture.dependencies)
            model.pickLogo(source)

            model.save()
            assertTrue(model.state.value.saveFailed)
            assertFalse(model.state.value.saved)
            model.onCleared()

            assertFalse(logo.exists())
        }

    @Test
    fun automaticTitleComesFromTheQueuedQuestions() =
        runTest {
            val model = PaperSettingsViewModel(PaperFixture().dependencies)

            assertEquals("Matematik yanlışları", model.state.value.automaticTitle)
        }

    @Test
    fun unsavedEditsAndPickedLogoSurviveProcessDeath() =
        runTest {
            val fixture = PaperFixture()
            val logo = syntheticImage("L")
            fixture.store.nextLogo = logo
            val handle = SavedStateHandle()
            val first = PaperSettingsViewModel(fixture.dependencies, handle)
            first.setTitle("Hafta sonu")
            first.change { it.copy(showDate = false, showName = false, showPageNumber = false, showSource = false) }
            first.change { it.copy(gapMm = 5, marginMm = 20) }
            first.pickLogo(source)

            // Süreç ölümünde onCleared çağrılmaz; yeni model yalnız saklanan durumu görür.
            val restored = PaperSettingsViewModel(fixture.dependencies, handle)

            assertEquals("Hafta sonu", restored.state.value.title)
            assertEquals(first.state.value.settings, restored.state.value.settings)
            assertEquals(
                logo,
                restored.state.value.settings
                    ?.logo,
            )
            restored.onCleared()
            assertFalse(logo.exists())
        }

    @Test
    fun aPickedLogoArrivingBeforeTheSettingsIsKept() =
        runTest {
            val fixture = PaperFixture()
            val store = BrokenSettingsStore(fixture.store)
            val gate = CompletableDeferred<Unit>()
            store.failing = false
            store.gate = gate
            val logo = syntheticImage("L")
            fixture.store.nextLogo = logo
            val model = PaperSettingsViewModel(fixture.dependencies.copy(settingsStore = store))

            model.pickLogo(source)
            gate.complete(Unit)

            assertEquals(
                logo,
                model.state.value.settings
                    ?.logo,
            )
            assertTrue(logo.exists())
            assertFalse(model.state.value.importingLogo)
        }

    @Test
    fun unreadableSettingsAreSaidAndCanBeRetried() =
        runTest {
            val fixture = PaperFixture()
            val store = BrokenSettingsStore(fixture.store)
            val model = PaperSettingsViewModel(fixture.dependencies.copy(settingsStore = store))
            assertTrue(model.state.value.loadFailed)

            store.failing = false
            model.load()

            assertFalse(model.state.value.loadFailed)
            assertEquals(PaperSettings(), model.state.value.settings)
        }

    @Test
    fun removedLogoStaysRemovedAfterProcessDeath() =
        runTest {
            val fixture = PaperFixture(store = FakeSettingsStore(PaperSettings(logo = syntheticImage("L"))))
            val handle = SavedStateHandle()
            PaperSettingsViewModel(fixture.dependencies, handle).removeLogo()

            val restored = PaperSettingsViewModel(fixture.dependencies, handle)

            assertNull(
                restored.state.value.settings
                    ?.logo,
            )
        }
}
