package com.yanlisdefteri.app.testing

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.paper.FilePaperDraft
import com.yanlisdefteri.app.paper.PaperExporter
import com.yanlisdefteri.app.paper.PaperPdf
import com.yanlisdefteri.app.paper.PaperPdfMaker
import com.yanlisdefteri.app.paper.PaperQuestion
import com.yanlisdefteri.app.paper.PaperQuestions
import com.yanlisdefteri.app.paper.PaperRequest
import com.yanlisdefteri.app.paper.PaperSettings
import com.yanlisdefteri.app.paper.PaperSettingsStore
import com.yanlisdefteri.app.paper.PaperSharer
import com.yanlisdefteri.app.paper.PdfPageRenderer
import com.yanlisdefteri.app.paper.SaveResult
import com.yanlisdefteri.app.ui.paper.PaperDependencies
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.sheet.SheetLayout
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

val testClock: Clock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC)

fun testDirectory(): File =
    File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "paper-${UUID.randomUUID()}")
        .also { check(it.mkdirs()) }

/** Kodla üretilen soru görseli; gerçek kitap sayfası kullanılmaz. */
fun syntheticImage(
    text: String,
    width: Int = 400,
    height: Int = 300,
): File {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = Color.BLACK
    paint.textSize = width / 12f
    canvas.drawText(text, width / 16f, height / 5f, paint)
    paint.color = Color.rgb(47, 100, 192)
    canvas.drawCircle(width / 2f, height / 2f, width / 8f, paint)
    val file = File(testDirectory(), "image.png")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return file
}

fun paperQuestion(
    id: String,
    topic: String?,
    subject: Subject = Subject.MATH,
    lowQuality: Boolean = false,
) = PaperQuestion(
    id = id,
    subject = subject,
    topicName = topic,
    source = "Deneme kitabı",
    image = syntheticImage("Soru $id"),
    widthPx = 400,
    heightPx = 300,
    textHeightPx = 0.0,
    lowQuality = lowQuality,
)

fun threeQuestions() = listOf(paperQuestion("1", "Olasılık"), paperQuestion("2", "Üçgenler"), paperQuestion("3", "Özdeşlikler"))

class FakeQuestions(
    questions: List<PaperQuestion> = threeQuestions(),
) : PaperQuestions {
    val stored = questions.associateBy { it.id }.toMutableMap()
    var failing = false

    override suspend fun byIds(ids: List<String>): List<PaperQuestion> {
        if (failing) throw IOException("okunamadı")
        return ids.mapNotNull { stored[it] }.reversed()
    }
}

class FakeSettingsStore(
    initial: PaperSettings = PaperSettings(),
) : PaperSettingsStore {
    override val settings = MutableStateFlow(initial)
    var failing = false
    var saveCount = 0
    var nextLogo: File? = null
    var importGate: CompletableDeferred<Unit>? = null
    val imported = mutableListOf<Uri>()

    /** Gerçek depo gibi yalnız ayar ekranının alanlarını yazar. */
    override suspend fun save(settings: PaperSettings) {
        if (failing) throw IOException("yazılamadı")
        saveCount++
        this.settings.update {
            settings.copy(
                layout = it.layout,
                showQrCode = it.showQrCode,
                showTitle = it.showTitle,
                showLogo = it.showLogo,
                showSubject = it.showSubject,
            )
        }
    }

    override suspend fun setLayout(layout: SheetLayout) = write { it.copy(layout = layout) }

    override suspend fun setShowQrCode(show: Boolean) = write { it.copy(showQrCode = show) }

    private fun write(change: (PaperSettings) -> PaperSettings) {
        if (failing) throw IOException("yazılamadı")
        settings.update(change)
    }

    override suspend fun importLogo(source: Uri): File? {
        imported += source
        importGate?.await()
        return nextLogo
    }
}

class FakeMaker : PaperPdfMaker {
    val requests = mutableListOf<PaperRequest>()
    var failing = false
    var error: IOException? = null
    var pageCount = 3
    var sizeBytes = 912_000L
    var softQuestionIds = emptySet<String>()
    var shrunkCount = 0

    /** İstek sırasına göre; kapı açılana kadar üretim bitmez. */
    val gates = mutableMapOf<Int, CompletableDeferred<Unit>>()

    override suspend fun make(request: PaperRequest): PaperPdf {
        val number = requests.size
        requests += request
        gates[number]?.await()
        error?.let { throw it }
        if (failing) throw IOException("üretilemedi")
        val name = "${request.title} 25.12.2026.pdf"
        return PaperPdf(File("sayfa-$number.pdf"), name, pageCount, sizeBytes, softQuestionIds, shrunkCount)
    }
}

class FakeRenderer : PdfPageRenderer {
    val calls = mutableListOf<Pair<Int, Int>>()
    var failing = false

    override suspend fun render(
        file: File,
        pageIndex: Int,
        widthPx: Int,
    ): Bitmap {
        calls += pageIndex to widthPx
        if (failing) throw IOException("çizilemedi")
        val height = widthPx * 297 / 210
        val bitmap = Bitmap.createBitmap(widthPx, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.textSize = widthPx / 20f
        canvas.drawText("Matematik yanlışları, sayfa ${pageIndex + 1}", widthPx / 16f, height / 10f, paint)
        paint.color = Color.rgb(200, 50, 43)
        canvas.drawCircle(widthPx / 3f, height / 3f, widthPx / 8f, paint)
        return bitmap
    }
}

class FakeExporter : PaperExporter {
    var result: SaveResult = SaveResult.Saved("İndirilenler", 1)
    var gate: CompletableDeferred<Unit>? = null
    val savedPdfs = mutableListOf<PaperPdf>()
    val savedImages = mutableListOf<PaperPdf>()

    override suspend fun savePdf(pdf: PaperPdf): SaveResult {
        savedPdfs += pdf
        gate?.await()
        return result
    }

    override suspend fun saveImages(pdf: PaperPdf): SaveResult {
        savedImages += pdf
        gate?.await()
        return result
    }
}

class FakeSharer : PaperSharer {
    override fun whatsAppIntent(pdf: PaperPdf): Intent = Intent("whatsapp").putExtra(Intent.EXTRA_TITLE, pdf.displayName)

    override fun shareIntent(pdf: PaperPdf): Intent = Intent("share")
}

class PaperFixture(
    queued: List<String> = listOf("1", "2", "3"),
    val questions: FakeQuestions = FakeQuestions(),
    val store: FakeSettingsStore = FakeSettingsStore(),
) {
    val draftFile = File(testDirectory(), "draft.txt")
    val draft = FilePaperDraft(draftFile, Dispatchers.Unconfined).apply { add(queued) }
    val maker = FakeMaker()
    val renderer = FakeRenderer()
    val exporter = FakeExporter()
    var needsPermission = false

    val dependencies =
        PaperDependencies(
            questions = questions,
            settingsStore = store,
            draft = draft,
            draftSaveFailed = draft.saveFailed,
            pdfMaker = maker,
            pageRenderer = renderer,
            exporter = exporter,
            sharer = FakeSharer(),
            clock = testClock,
            needsStoragePermission = { needsPermission },
        )

    fun queuedIds() = draft.entries.value.map { it.questionId }
}
