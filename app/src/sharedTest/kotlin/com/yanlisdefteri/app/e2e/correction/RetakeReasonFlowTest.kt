@file:Suppress("InvalidPackageDeclaration", "ktlint:standard:package-name")

package com.yanlisdefteri.app.flow.correction

import android.graphics.Bitmap
import com.yanlisdefteri.app.paper.PdfPageRenderer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.flow.see
import com.yanlisdefteri.app.flow.tap
import com.yanlisdefteri.app.flow.waitUntil
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.ai.AiReply
import com.yanlisdefteri.app.testing.ai.FakeAiAnswer
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import com.yanlisdefteri.app.testing.samples.SamplePage
import com.yanlisdefteri.app.ui.paper.PreviewDestination
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class RetakeReasonFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val flow by lazy { CorrectionFlow(compose) }

    @Before
    fun setUp() = flow.setUp()

    private var preview: ActivityScenario<ComponentActivity>? = null

    @After
    fun tearDown() {
        preview?.close()
        flow.tearDown()
    }

    private fun keepFirstFailed(remaining: Int) {
        flow.robot.waitUntil { compose.onAllNodes(hasText(KEEP)).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(hasText(KEEP)).onFirst().performScrollTo().performClick()
        flow.robot.waitUntil { flow.retakes().size == remaining }
        flow.awaitProcessed()
    }

    // Robolectric'te PdfRenderer yoktur; sayfa resmi dışında A4 ekranının bıraktığı gerçek kâğıt önizlenir.
    private fun showPreview() {
        flow.close()
        val paper = flow.robot.application.container.paper
        val blankPages =
            object : PdfPageRenderer {
                override suspend fun render(
                    file: File,
                    pageIndex: Int,
                    widthPx: Int,
                ): Bitmap = Bitmap.createBitmap(widthPx, widthPx, Bitmap.Config.ARGB_8888)
            }
        preview = ActivityScenario.launch(ComponentActivity::class.java)
        preview?.onActivity { activity ->
            activity.setContent {
                YanlisDefteriTheme {
                    PreviewDestination(paper.copy(pageRenderer = blankPages), emptyList(), onBack = {}, onPrint = {})
                }
            }
        }
    }

    @Test
    @Covers("AKIS-07", "SON-05")
    fun blurredAndCutPhotosSayWhyAndKeptOnesAreMarkedUpToTheSheet() {
        val question = FakeAiAnswer.Question(complete = false, missing = "sağ taraf")
        val cut = FakeAiAnswer.build(listOf(question), retakeReason = "kenar_kesik", cutEdge = "sag")
        FakeAiServer().use { server ->
            server.enqueue(AiReply(answer = cut))
            flow.connect(server.baseUrl, FakeAiServer.MODEL)
            flow.shareAndProcess(flow.unreadablyBlurred(), flow.sample(SamplePage.CUT_RIGHT))
            val robot = flow.robot

            robot.see("2 fotoğraf olmadı")
            robot.see("Fotoğraf bulanık")
            robot.see("Sağ kenar kesik")
            assertEquals(2, flow.retakes().size)
            assertTrue(flow.drafts().isEmpty())

            keepFirstFailed(remaining = 1)
            keepFirstFailed(remaining = 0)

            robot.see("2 soru hazır")
            val drafts = flow.drafts()
            assertEquals(listOf(true, true), drafts.map { it.lowQuality })
            robot.waitUntil {
                compose.onAllNodes(hasContentDescription("Soru ", substring = true)).fetchSemanticsNodes().size == 2
            }
            robot.tap("2 soruyu deftere kaydet")

            robot.see("Defter")
            assertEquals(listOf(true, true), flow.saved().map { it.lowQuality })
            robot.waitUntil {
                compose.onAllNodes(hasContentDescription("Üçgenler seç")).fetchSemanticsNodes().size == 2
            }
            compose.onAllNodes(hasContentDescription("Üçgenler seç")).onFirst().performClick()
            robot.tap("Tümünü seç")
            robot.tap("A4 yap")
            robot.see("Önizle")
            showPreview()

            robot.see("2 soru baskıda yumuşak çıkabilir")
        }
    }

    private companion object {
        const val KEEP = "Yine de kaydet"
    }
}
