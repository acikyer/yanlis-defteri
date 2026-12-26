package com.yanlisdefteri.app.ui.paper

import androidx.lifecycle.SavedStateHandle
import com.yanlisdefteri.app.testing.FakeQuestions
import com.yanlisdefteri.app.testing.PaperFixture
import com.yanlisdefteri.app.testing.question
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.sheet.SheetLayout
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class A4ViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private fun model(
        fixture: PaperFixture,
        ids: List<String> = emptyList(),
        saved: SavedStateHandle = SavedStateHandle(),
    ) = A4ViewModel(fixture.dependencies, ids, saved)

    @Test
    fun routeIdsAreAddedOnceEvenAfterRecreation() =
        runTest {
            val fixture = PaperFixture(queued = listOf("1"))
            val saved = SavedStateHandle()
            val first = model(fixture, listOf("1", "2"), saved)
            first.remove("2")

            model(fixture, listOf("1", "2"), saved)

            assertEquals(listOf("1"), fixture.queuedIds())
        }

    @Test
    fun deletedQuestionsDropOutAndOrderFollowsTheDraft() =
        runTest {
            val fixture = PaperFixture(queued = listOf("3", "9", "1"))

            val model = model(fixture)

            assertEquals(
                listOf("3", "1"),
                model.state.value.items
                    .map { it.id },
            )
            assertEquals(listOf("3", "1"), fixture.queuedIds())
            fixture.questions.stored.remove("3")
            model.refresh()
            assertEquals(listOf("1"), fixture.queuedIds())
        }

    @Test
    fun failedLoadKeepsTheDraft() =
        runTest {
            val fixture = PaperFixture()
            fixture.questions.failing = true

            val model = model(fixture)

            assertTrue(model.state.value.loadFailed)
            assertFalse(model.state.value.loading)
            assertEquals(listOf("1", "2", "3"), fixture.queuedIds())
        }

    @Test
    fun spokenNamesDifferOnlyForRepeatedTopics() =
        runTest {
            val questions =
                FakeQuestions(listOf(question("1", "Üslü"), question("2", "Üslü"), question("3", null, Subject.SCIENCE)))

            val items = model(PaperFixture(questions = questions)).state.value.items

            assertEquals(listOf("Üslü, 1. soru", "Üslü, 2. soru", "Fen Bilimleri"), items.map { it.spokenName })
            assertEquals(listOf("Üslü", "Üslü", "Fen Bilimleri"), items.map { it.name })
        }

    @Test
    fun fastSettingChangesDoNotOverwriteEachOther() =
        runTest {
            val fixture = PaperFixture()
            val model = model(fixture)

            model.setQrCode(false)
            model.selectLayout(SheetLayout.CUTOUT)

            val settings = fixture.store.settings.value
            assertFalse(settings.showQrCode)
            assertEquals(SheetLayout.CUTOUT, settings.layout)
        }
}
