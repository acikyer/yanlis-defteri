package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.e2e.processing.ProcessingHarness
import com.yanlisdefteri.app.flow.FlowRobot
import com.yanlisdefteri.app.flow.see
import com.yanlisdefteri.app.flow.tap
import com.yanlisdefteri.app.flow.tapDescription
import com.yanlisdefteri.app.flow.waitUntil
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SampleFiles
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.QuestionStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** PdfRenderer Robolectric'te çalışmadığı için yalnız telefonda koşar. */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class PdfNotebookFlowTest {
    @get:Rule(order = 0)
    val harness = ProcessingHarness()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val robot by lazy { FlowRobot(compose) }
    private val files by lazy { SampleFiles(harness.application) }

    @Before
    fun awaitStartup() {
        runBlocking { harness.application.startup.join() }
    }

    @After
    fun removeSharedFiles() = files.close()

    @Test
    @Covers("AKIS-12")
    fun twoPdfPagesBecomeSeparateQuestionsInTheNotebook() =
        with(robot) {
            val intent = files.shareIntent(listOf(files.pdf())).setClass(application, MainActivity::class.java)
            ActivityScenario.launch<MainActivity>(intent).use {
                tapDescription("Sayfa 1")
                tapDescription("Sayfa 2")

                tap("2 sayfadaki soruları ayır")

                waitUntil { runBlocking { harness.photos().size } == 2 }
                runBlocking { harness.awaitProcessed(harness.photos().map { it.id }) }
                tap("Sonuçları gör")
                see("2 soru hazır")
                waitUntil {
                    compose.onAllNodes(hasContentDescription("Soru 2, Konu yok")).fetchSemanticsNodes().size == 1
                }
                tap("2 soruyu deftere kaydet")
                see("Defter")
                see("2 soru")
                val rows = hasText("Konusuz soru") and hasClickAction()
                waitUntil { compose.onAllNodes(rows).fetchSemanticsNodes().size == 2 }

                val photos = runBlocking { harness.photos() }
                val questions = runBlocking { harness.questions() }
                assertEquals(List(2) { PhotoSource.PDF }, photos.map { it.source })
                assertEquals(List(2) { QuestionStatus.SAVED }, questions.map { it.status })
                assertEquals(photos.map { it.id }.toSet(), questions.map { it.photoId }.toSet())
                val images =
                    questions.map {
                        harness.data.files
                            .file(it.imageFile)
                            .readBytes()
                            .toList()
                    }
                assertEquals(2, images.distinct().size)
            }
        }
}
