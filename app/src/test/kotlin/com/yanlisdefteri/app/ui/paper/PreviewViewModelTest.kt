package com.yanlisdefteri.app.ui.paper

import com.yanlisdefteri.app.paper.PaperSettings
import com.yanlisdefteri.app.paper.image.PaperImageException
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.FakeQuestions
import com.yanlisdefteri.app.testing.PaperFixture
import com.yanlisdefteri.app.testing.paperQuestion
import com.yanlisdefteri.core.sheet.QuestionSize
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class PreviewViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private fun model(
        fixture: PaperFixture,
        ids: List<String> = emptyList(),
    ) = PreviewViewModel(fixture.dependencies, ids)

    @Test
    fun requestCarriesOrderScaleTitleAndDate() =
        runTest {
            val fixture = PaperFixture(queued = listOf("2", "1"))
            fixture.draft.setSize("2", QuestionSize.LARGE)

            model(fixture)

            val request = fixture.maker.requests.single()
            assertEquals(listOf("2", "1"), request.items.map { it.question.id })
            assertEquals(QuestionSize.LARGE, request.items.first().size)
            assertEquals("Matematik yanlışları", request.title)
            assertEquals(LocalDate.of(2026, 12, 25), request.date)
        }

    @Test
    @Covers("AYK-02")
    fun customTitleWins() =
        runTest {
            val fixture = PaperFixture()
            fixture.store.settings.value = PaperSettings(customTitle = "Hafta sonu")

            model(fixture)

            assertEquals(
                "Hafta sonu",
                fixture.maker.requests
                    .single()
                    .title,
            )
        }

    @Test
    fun aChangedRequestNeverShowsTheOlderPdf() =
        runTest {
            val fixture = PaperFixture()
            val old = CompletableDeferred<Unit>()
            val new = CompletableDeferred<Unit>()
            fixture.maker.gates[0] = old
            fixture.maker.gates[1] = new
            val model = model(fixture)

            fixture.draft.remove("1")
            old.complete(Unit)

            assertEquals(PreviewContent.Making, model.state.value.content)
            assertNull(model.whatsAppIntent())
            new.complete(Unit)
            assertEquals("sayfa-1.pdf", model.readyPdf()?.file?.name)
        }

    @Test
    fun aChangeAfterReadyHidesThePdfWhileRemaking() =
        runTest {
            val fixture = PaperFixture()
            fixture.maker.gates[1] = CompletableDeferred()
            val model = model(fixture)

            fixture.store.settings.value = PaperSettings(showDate = false)

            assertNull(model.readyPdf())
        }

    @Test
    fun aRunningSaveIsDroppedWhenTheRequestChanges() =
        runTest {
            val fixture = PaperFixture()
            val gate = CompletableDeferred<Unit>()
            fixture.exporter.gate = gate
            val model = model(fixture)
            model.save(SaveKind.PDF)

            fixture.draft.remove("1")
            gate.complete(Unit)

            assertNull(model.state.value.message)
            assertEquals(false, model.state.value.saving)
        }

    @Test
    fun failureThenRetry() =
        runTest {
            val fixture = PaperFixture()
            fixture.maker.failing = true
            val model = model(fixture)
            assertEquals(PreviewContent.Failed(), model.state.value.content)

            fixture.maker.failing = false
            model.retry()

            assertTrue(model.state.value.content is PreviewContent.Ready)
            assertEquals(2, fixture.maker.requests.size)
        }

    @Test
    fun unreadableSettingsFailThePreviewAndRetryRecovers() =
        runTest {
            val fixture = PaperFixture()
            val store = BrokenSettingsStore(fixture.store)
            val model = PreviewViewModel(fixture.dependencies.copy(settingsStore = store), emptyList())
            assertEquals(PreviewContent.Failed(), model.state.value.content)

            store.failing = false
            model.retry()

            assertTrue(model.state.value.content is PreviewContent.Ready)
            assertEquals(1, fixture.maker.requests.size)
        }

    @Test
    fun fixedIdsIgnoreTheDraft() =
        runTest {
            val fixture = PaperFixture(queued = listOf("1"))

            model(fixture, listOf("3", "2", "3"))

            assertEquals(
                listOf("3", "2"),
                fixture.maker.requests
                    .single()
                    .items
                    .map { it.question.id },
            )
            assertEquals(listOf("1"), fixture.queuedIds())
        }

    @Test
    fun deniedPermissionAndShareFailureLeaveMessages() =
        runTest {
            val model = model(PaperFixture())

            model.permissionDenied(SaveKind.PDF, blocked = false)
            assertEquals(PreviewMessage.PermissionDenied(SaveKind.PDF, blocked = false), model.state.value.message)
            model.shareFailed()
            assertEquals(PreviewMessage.ShareFailed, model.state.value.message)
        }

    @Test
    fun sizeUsesTurkishDecimalComma() {
        assertEquals("0,9", megabytes(912_000))
        assertEquals("12,3", megabytes(12_300_000))
        assertEquals("0,1", megabytes(900))
    }

    @Test
    fun brokenQuestionImageIsNamedByNumberAndTopic() =
        runTest {
            val fixture = PaperFixture()
            fixture.maker.error = PaperImageException("2", File("soru.png"))

            val model = model(fixture)

            assertEquals(PreviewContent.Failed(BrokenImage.Question(2, "Üçgenler")), model.state.value.content)
        }

    @Test
    fun brokenLogoIsToldApartFromQuestions() =
        runTest {
            val fixture = PaperFixture()
            fixture.maker.error = PaperImageException(null, File("logo.png"))

            val model = model(fixture)

            assertEquals(PreviewContent.Failed(BrokenImage.Logo), model.state.value.content)
        }

    @Test
    fun saveAskedBeforeThePdfRunsOnceItIsReady() =
        runTest {
            val fixture = PaperFixture()
            val gate = CompletableDeferred<Unit>()
            fixture.maker.gates[0] = gate
            val model = model(fixture)

            model.save(SaveKind.PDF)
            assertEquals(0, fixture.exporter.savedPdfs.size)
            gate.complete(Unit)
            model.retry()

            assertEquals(1, fixture.exporter.savedPdfs.size)
        }

    @Test
    fun softPrintAndLowQualityCountEachQuestionOnce() =
        runTest {
            val questions =
                FakeQuestions(listOf(paperQuestion("1", "Olasılık", lowQuality = true), paperQuestion("2", "Üçgenler")))
            val fixture = PaperFixture(queued = listOf("1", "2"), questions = questions)
            fixture.maker.softQuestionIds = setOf("1", "2")

            val model = model(fixture)

            assertEquals(2, (model.state.value.content as PreviewContent.Ready).lowQualityCount)
        }
}
