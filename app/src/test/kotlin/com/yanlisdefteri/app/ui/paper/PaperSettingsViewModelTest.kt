package com.yanlisdefteri.app.ui.paper

import android.net.Uri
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
}
