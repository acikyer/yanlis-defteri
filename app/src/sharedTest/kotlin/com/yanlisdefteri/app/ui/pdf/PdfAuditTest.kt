package com.yanlisdefteri.app.ui.pdf

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.pdf.PdfFile
import com.yanlisdefteri.app.pdf.PdfOpenException
import com.yanlisdefteri.app.pdf.PdfPageExporter
import com.yanlisdefteri.app.pdf.PdfProblem
import com.yanlisdefteri.app.pdf.PdfReader
import com.yanlisdefteri.app.testing.FakeIntake
import com.yanlisdefteri.app.testing.FakePdfFile
import com.yanlisdefteri.app.testing.FakePdfReader
import com.yanlisdefteri.app.testing.fakeUri
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.app.ui.setStage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** PDF ekranının durumları: listede olmayan, küçük ya da sessiz düğme kalmaz. */
@RunWith(AndroidJUnit4::class)
open class PdfAuditTest {
    @get:Rule
    val compose = createComposeRule()

    private var reader: PdfReader = FakePdfReader(FakePdfFile(3))

    @Composable
    private fun Stage(log: (String) -> Unit) {
        val model =
            remember {
                val cache = ApplicationProvider.getApplicationContext<Context>().cacheDir
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
                PdfPagesViewModel(SavedStateHandle(), fakeUri(1), reader, PdfPageExporter(cache), FakeIntake(), scope)
            }
        PdfPagesScreen(model, { log("geri") }, { log("başka pdf") }, { log("eklendi") })
    }

    private fun stage(): () -> Unit = compose.setStage { log -> Stage(log) }

    private fun audit(vararg expected: String) {
        val result = ScreenAuditor(compose, listOf("PDF’ten soru alma"), expected.toList()).audit()

        assertEquals(expected.sorted(), result.matched.map { it.code }.sorted())
    }

    private fun selectFirstPage() {
        compose.onNodeWithContentDescription("Sayfa 1").performClick()
        compose.waitForIdle()
    }

    @Test
    fun pagesListOnlyKnownButtons() {
        stage()
        audit("PDF-01", "PDF-02", "PDF-03")

        selectFirstPage()

        audit("PDF-01", "PDF-02", "PDF-03")
    }

    @Test
    fun loadingListsOnlyBack() {
        reader =
            object : PdfReader {
                override suspend fun open(uri: Uri): PdfFile = awaitCancellation()
            }
        stage()

        audit("PDF-01")
    }

    @Test
    fun brokenFileListsOnlyKnownButtonsAndNoneIsSilent() {
        reader = FakePdfReader(failure = PdfOpenException(PdfProblem.CORRUPT))
        val reset = stage()
        audit("PDF-01", "PDF-04")

        val pressed = DeadButtonProbe(compose, reset).probe()

        assertEquals(setOf("Geri", "Başka PDF seç"), pressed.toSet())
    }

    @Test
    fun noButtonWithASelectionIsSilent() {
        val reset = stage()
        val open = {
            reset()
            selectFirstPage()
        }

        val pressed = DeadButtonProbe(compose, open).probe()

        assertEquals(setOf("Geri", "Sayfa 1", "Sayfa 2", "Sayfa 3", "1 sayfadaki soruları ayır"), pressed.toSet())
    }
}
