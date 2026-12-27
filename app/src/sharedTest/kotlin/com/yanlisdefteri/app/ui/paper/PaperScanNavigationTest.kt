package com.yanlisdefteri.app.ui.paper

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.scan.DetectedCode
import com.yanlisdefteri.app.scan.scanDependencies
import com.yanlisdefteri.app.testing.FakeRenderer
import com.yanlisdefteri.app.testing.SyntheticQuestion
import com.yanlisdefteri.app.testing.TestNotebook
import com.yanlisdefteri.app.testing.testClock
import com.yanlisdefteri.app.ui.navigation.A4Route
import com.yanlisdefteri.app.ui.navigation.QrScanRoute
import com.yanlisdefteri.app.ui.notebook.SynchronousImages
import com.yanlisdefteri.app.ui.scan.CameraStatus
import com.yanlisdefteri.app.ui.scan.ScanActions
import com.yanlisdefteri.app.ui.scan.ScanScreen
import com.yanlisdefteri.app.ui.scan.scanGraph
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.qr.QrPayload
import com.yanlisdefteri.data.question.AiTags
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_MILLIS = 20_000L

/** A4, ayarlar, önizleme ve karekod ekranları gerçek veri katmanıyla. */
@RunWith(AndroidJUnit4::class)
class PaperScanNavigationTest {
    @get:Rule
    val compose = createComposeRule()

    private val notebook = TestNotebook()
    private val curriculum = flowOf(CurriculumParser.bundled())
    private lateinit var navigation: NavHostController

    private fun showSynchronously(content: @Composable () -> Unit) =
        compose.setContent { YanlisDefteriTheme { SynchronousImages(content) } }

    private fun show(ids: List<String>) {
        // Robolectric PdfRenderer'ı çalıştıramaz; gerçek çizim PaperRenderingTest'te denenir.
        val paper =
            paperDependencies(notebook.data, notebook.context, testClock, curriculum).copy(pageRenderer = FakeRenderer())
        val scan = scanDependencies(notebook.data, testClock, curriculum)
        showSynchronously {
            navigation = rememberNavController()
            NavHost(navigation, startDestination = A4Route(ids)) {
                paperGraph(navigation, paper, onAddQuestions = {}, onPrint = {})
                scanGraph(navigation, scan, onClose = { navigation.popBackStack() }, onOpenQuestion = {}) { model, close, _ ->
                    val state = model.state.collectAsStateWithLifecycle()
                    ScanScreen(
                        camera = CameraStatus.READY,
                        state = state.value,
                        markers = null,
                        torchOn = null,
                        actions = ScanActions(close, {}, model::answer, model::dismiss, {}, {}, {}, {}),
                        preview = {
                            Button(onClick = { model.onCodes(listOf(DetectedCode(QrPayload.encode(ids[0]), emptyList()))) }) {
                                Text("kod göster")
                            }
                        },
                    )
                }
            }
        }
    }

    private fun waitFor(text: String) =
        compose.waitUntil(WAIT_MILLIS) { compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun savedQuestionsAreSettledPrintedAndAnsweredByQrCode() {
        val ids =
            runBlocking {
                notebook.save(
                    listOf(SyntheticQuestion("Bir"), SyntheticQuestion("İki")),
                    AiTags(subject = Subject.MATH, topicId = "mat.carpanlar-ve-katlar"),
                )
            }
        show(ids)
        waitFor("2 soru seçili")
        waitFor("Çarpanlar ve Katlar")

        compose.onNodeWithContentDescription("Başlık, tarih ve logo").performClick()
        waitFor("Matematik yanlışları")
        compose.onNodeWithText("Ad soyad alanı").performScrollTo().performClick()
        compose.onNodeWithText("Kaydet").performClick()
        waitFor("A4 hazırla")
        val sheet =
            runBlocking {
                notebook.data.settings.settings
                    .first()
                    .preferences.sheet
            }
        assertEquals(false, sheet.showName)

        compose.onNodeWithText("Önizle").performClick()
        waitFor("Matematik yanlışları 25.12.2026.pdf")
        compose.waitUntil(WAIT_MILLIS) {
            compose.onAllNodes(hasContentDescription("Sayfa 1 / 1")).fetchSemanticsNodes().isNotEmpty()
        }

        compose.runOnUiThread { navigation.navigate(QrScanRoute) }
        compose.onNodeWithText("kod göster").performClick()
        waitFor("Çarpanlar ve Katlar")
        compose.onNodeWithText("Çözüldü").performClick()
        waitFor("Çözüldü olarak kaydedildi")

        val answered = runBlocking { notebook.data.questions.get(ids[0]) }
        assertEquals(1, answered?.streak)
        compose.onNodeWithText("Çözüldü olarak kaydedildi").assertIsDisplayed()
    }
}
