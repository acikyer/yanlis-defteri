package com.yanlisdefteri.app.e2e.paper

import android.graphics.Bitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.e2e.AppE2eTest
import com.yanlisdefteri.app.paper.PdfPageRenderer
import com.yanlisdefteri.app.testing.samples.SampleEntry
import com.yanlisdefteri.app.testing.seed.write
import com.yanlisdefteri.app.testing.system.onRobolectric
import org.junit.Before
import java.io.File
import java.time.format.DateTimeFormatter

private const val PDF_WAIT_MS = 60_000L
private const val REMOVE_SUFFIX = ", çıkar"

/** A4 akışının ortak adımları; doğrulama hep üretilen dosyadan yapılır. */
@Suppress("TooManyFunctions")
abstract class PaperE2eTest : AppE2eTest() {
    protected val context: YanlisDefteriApplication get() = ApplicationProvider.getApplicationContext()

    protected val printedDate: String get() = app.today.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))

    /** Örnekleri gerçek sıra deposuna koyar; Defterden seçme ayrıca AKIS-16'da sınanır. */
    protected fun openPaper(samples: List<SampleEntry> = app.entries) {
        app.container.paper.draft
            .add(samples.map { app.ids.getValue(it.id) })
        reopenPaper(samples.size)
    }

    @Before
    fun drawBlankPreviewPagesOnJvm() {
        if (!onRobolectric) return
        // Robolectric PdfRenderer açamaz; yalnız ekrandaki sayfa resmi boş çizilir, PDF gerçek üretilir.
        val blank =
            PdfPageRenderer { _, _, width -> Bitmap.createBitmap(width, width * 297 / 210, Bitmap.Config.ARGB_8888) }
        val container = app.container
        container.write("paper\$delegate", lazyOf(container.paper.copy(pageRenderer = blank)))
    }

    protected fun reopenPaper(count: Int) {
        launchHome()
        tab("A4")
        waitText("$count soru seçili")
        waitText("Önizle")
        waitUntil { rowNames().size == count }
    }

    /** Ekrandaki sıra, yukarıdan aşağıya. */
    protected fun rowNames(): List<String> =
        compose
            .onAllNodes(hasContentDescription(REMOVE_SUFFIX, substring = true))
            .fetchSemanticsNodes()
            .sortedBy { it.positionInRoot.y }
            .map { node ->
                checkNotNull(node.config.getOrNull(SemanticsProperties.ContentDescription))
                    .first()
                    .removeSuffix(REMOVE_SUFFIX)
            }

    protected fun idOf(name: String): String = app.ids.getValue(app.entries.single { name(it) == name }.id)

    protected fun ids(samples: List<SampleEntry>) = samples.map { app.ids.getValue(it.id) }

    protected fun row(
        action: String,
        entry: SampleEntry,
    ) = compose.onNodeWithContentDescription("${name(entry)}, $action")

    private fun pdfs(): Set<File> =
        File(context.cacheDir, "shared/paper")
            .walk()
            .filter { it.extension == "pdf" }
            .toSet()

    protected fun awaitNewPdf(press: () -> Unit): File {
        val before = pdfs()
        press()
        compose.waitUntil(PDF_WAIT_MS) {
            // Yalnız dosyaya bakan koşul ana döngüyü ilerletmez.
            compose.waitForIdle()
            (pdfs() - before).isNotEmpty()
        }
        compose.waitUntil(PDF_WAIT_MS) {
            compose.onAllNodes(hasText("WhatsApp’la gönder") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        return (pdfs() - before).single()
    }

    /** A4 ekranından önizlemeye gider, dosyayı okur ve geri döner. */
    protected fun printed(): PrintedPdf {
        val pdf = PrintedPdf(awaitNewPdf { click("Önizle") })
        tap("Geri")
        waitText("Önizle")
        return pdf
    }

    protected fun openSettings() {
        tap("Başlık, tarih ve logo")
        waitText("Tarih")
    }

    protected fun saveSettings() {
        click("Kaydet")
        waitText("Önizle")
    }

    protected fun typeTitle(title: String) {
        compose.onNode(hasSetTextAction()).performScrollTo().performTextReplacement(title)
        compose.waitForIdle()
    }

    protected fun stepper(
        group: String,
        button: String,
    ) = compose.onNode(
        hasContentDescription(button) and hasAnyAncestor(hasContentDescription(group)),
    )

    protected fun step(
        group: String,
        button: String,
        times: Int,
    ) = repeat(times) {
        stepper(group, button).performScrollTo().performClick()
        compose.waitForIdle()
    }

    protected fun exists(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
}
