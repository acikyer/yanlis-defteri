package com.yanlisdefteri.app.e2e

import android.Manifest
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.e2e.paper.PaperE2eTest
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.ForeignSources
import com.yanlisdefteri.app.testing.IdleWorkerFactory
import com.yanlisdefteri.app.testing.PermissionAnswers
import com.yanlisdefteri.app.testing.initQuietWorkManager
import com.yanlisdefteri.app.testing.samples.SampleImages
import com.yanlisdefteri.app.testing.samples.SamplePage
import com.yanlisdefteri.app.testing.shareIntent
import com.yanlisdefteri.app.testing.system.grantOnDevice
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.queue.NewPhoto
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

private const val HOME = "Süreli deneme"
private const val NOTEBOOK = "6 soru"
private const val SETTINGS = "Yapay zekâ bağlantısı"
private const val TOPICS = "3 ve üstü"
private const val BOOK = "Deneme Defteri A"
private const val PAPER = "Önizle"
private const val RESULTS = "Dokunup kontrol edebilirsin"
private const val CARD_FRONT = "Kâğıtta çöz, sonra kaydır ya da dokun"
private const val NOTEBOOK_AFTER_CAPTURE = "6 soru"
private const val REPORTS = "Karneye dokununca açılır, oradan PDF yapılıp paylaşılır."

/** [reach] önceki ekrana götürür, [open] hedefi açar; [confirm] geri hareketinin sorduğu onaydır. */
private class BackCase(
    val previous: String,
    val arrived: String,
    val reach: () -> Unit,
    val open: () -> Unit,
    val confirm: String? = null,
)

// "İnternet yokken" ekranından geri, ağı kesmek gerektiği için FlowBackOfflineE2eTest'te (JVM).
@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class FlowBackE2eTest : PaperE2eTest() {
    private fun settings() = tap("Ayarlar")

    private fun notebook() = tab("Defter")

    private fun teacherList() {
        notebook()
        tap("Öğretmene sor listesi")
    }

    private fun topics() = tab("Konular")

    private fun books() {
        topics()
        click("Kitaplar")
    }

    private fun paper() {
        app.container.paper.draft
            .add(ids(app.entries.take(1)))
        tab("A4")
        waitText("1 soru seçili")
    }

    private fun reports() {
        settings()
        scrollClick("Haftalık karneler")
    }

    private fun selectOne() {
        notebook()
        click("Sık liste")
        select(app.entries.first())
    }

    private fun openFirstReport() {
        val row = hasContentDescription("çözülen", substring = true)
        waitUntil { exists(row) }
        compose.onAllNodes(row)[0].performClick()
    }

    private fun tabCases() =
        listOf(
            BackCase(HOME, NOTEBOOK, {}, ::notebook),
            BackCase(HOME, TOPICS, {}, ::topics),
            BackCase(HOME, PAPER, {}, ::paper),
        )

    private fun homeCases() =
        listOf(
            BackCase(HOME, SETTINGS, {}, ::settings),
            BackCase(HOME, "Karekod oku", {}, { tap("Karekod oku") }),
            BackCase(HOME, "Kâğıtta çöz, sonra kaydır ya da dokun", {}, { scrollClick("Bugün tekrar edilecek") }),
            BackCase(HOME, "Denemeyi başlat", {}, { scrollClick(HOME) }),
            BackCase("Denemeyi başlat", "Bitir", { scrollClick(HOME) }, { click("Denemeyi başlat") }, "Kaydetmeden çık"),
        )

    private fun settingsCases() =
        listOf(
            BackCase(SETTINGS, "Soru ne zaman yeniden gelir", ::settings, { scrollClick("Tekrar hedefi") }),
            BackCase(SETTINGS, "Kâğıt ayarları", ::settings, { scrollClick("A4 düzeni") }),
            BackCase(SETTINGS, REPORTS, ::settings, { scrollClick("Haftalık karneler") }),
            BackCase(REPORTS, "En zayıf üç konu", ::reports, ::openFirstReport),
        )

    private fun notebookCases() =
        listOf(
            BackCase(NOTEBOOK, "6 soruyu göster", ::notebook, { tap("Süz") }),
            BackCase(NOTEBOOK, SEARCH_HINT, ::notebook, { tap("Ara") }),
            BackCase(NOTEBOOK, "2 soru bekliyor", ::notebook, { tap("Öğretmene sor listesi") }),
            BackCase("1 soru seçili", "1 soruyu etiketle", ::selectOne, { click("Etiketle") }),
            BackCase("2 soru bekliyor", "Önizleme", ::teacherList, { click("2 soruyu PDF yapıp gönder") }),
        )

    private fun topicAndPaperCases() =
        listOf(
            BackCase(HOME, BOOK, {}, ::books),
            BackCase(TOPICS, "Yanlış konular", ::topics, { tap("Liste olarak gör") }),
            BackCase(PAPER, "Kâğıt ayarları", ::paper, { tap("Başlık, tarih ve logo") }),
            BackCase(PAPER, "Önizleme", ::paper, { click(PAPER) }),
        )

    @Test
    @Covers("AKIS-32")
    fun systemBackReturnsToThePreviousScreen() {
        grantOnDevice(Manifest.permission.CAMERA)

        verify(tabCases() + homeCases() + settingsCases() + notebookCases() + topicAndPaperCases())
    }

    private fun verify(cases: List<BackCase>) =
        cases.forEach { case ->
            launchHome()
            case.reach()
            shown(case.previous)
            case.open()
            shown(case.arrived)
            systemBack()
            case.confirm?.let(::click)
            shown(case.previous)
            waitGone(case.arrived)
            assertFalse(case.arrived, hasLeftApp())
        }

    private fun samplePhoto(): ByteArray {
        val full = SampleImages.bitmap(SamplePage.CLEAN)
        val output = ByteArrayOutputStream()
        check(full.compress(Bitmap.CompressFormat.JPEG, 90, output))
        full.recycle()
        return output.toByteArray()
    }

    private fun gallery() = click("Galeri")

    private fun queue() = click("1 fotoğraf işleniyor")

    private fun results() = scrollClick("2 soru hazır")

    private fun questionInfo() {
        notebook()
        click("Sık liste")
        revealText(name(app.entries.first()))
        click(name(app.entries.first()))
    }

    private fun editor() {
        questionInfo()
        tap("Görseli düzelt")
    }

    private fun backOfCard() {
        scrollClick("Bugün tekrar edilecek")
        waitText(CARD_FRONT)
    }

    // Kartların hangisi sırada olursa olsun çözüm düğmesi görünsün.
    private fun seedSolutions() =
        runBlocking {
            app.ids.values.forEach {
                val file = app.data.files.write(StoreFolder.ORIGINALS, "jpg") { out -> out.write(samplePhoto()) }
                app.data.questions.setSolution(it, file)
            }
        }

    /** Sıradaki bir fotoğraf ile ikisi de deftere girmemiş, biri tekrarlı iki soru. */
    private fun seedCapture() =
        runBlocking {
            val photos = app.data.photoQueue
            val existing = stored(app.entries.first())
            val image = samplePhoto()
            val original = app.data.files.write(StoreFolder.ORIGINALS, "jpg") { it.write(image) }
            photos.enqueue(listOf(NewPhoto(original, PhotoSource.CAMERA)))
            val drafted = checkNotNull(photos.claimNext())
            val drafts =
                List(2) {
                    val file = app.data.files.write(StoreFolder.ORIGINALS, "jpg") { out -> out.write(image) }
                    NewQuestion(
                        QuestionImage(
                            recipe = existing.recipe,
                            imageFile = file,
                            thumbFile = file,
                            widthPx = existing.widthPx,
                            heightPx = existing.heightPx,
                            textHeightPx = existing.textHeightPx,
                            sourceDpi = existing.sourceDpi,
                            hasColor = false,
                            lowQuality = false,
                            contentHash = existing.contentHash,
                        ),
                    )
                }
            val ids = photos.complete(drafted.id, drafts)
            check(app.data.questions.markDuplicate(ids.first(), existing.id))
            photos.enqueue(listOf(NewPhoto(original, PhotoSource.CAMERA)))
        }

    private fun captureCases() =
        listOf(
            BackCase(HOME, "Soru çek", {}, { click("Fotoğraf çek") }),
            BackCase(HOME, "Fotoğraf seç", {}, ::gallery),
            BackCase(HOME, "Fotoğraflar işleniyor", {}, ::queue),
            BackCase(HOME, RESULTS, {}, ::results),
            BackCase(RESULTS, "Bu soru defterde var", ::results, { click("1 soru defterde zaten var") }),
        )

    private fun questionCases() =
        listOf(
            BackCase(NOTEBOOK_AFTER_CAPTURE, "Soru bilgisi", ::notebook, ::questionInfo),
            BackCase("Soru bilgisi", "Ders ve konu", ::questionInfo, { scrollClick("Ders") }),
            BackCase("Soru bilgisi", "Kitap ve test", ::questionInfo, { scrollClick("Kitap") }),
            BackCase("Soru bilgisi", "Düzeltme", ::questionInfo, { tap("Görseli düzelt") }),
            BackCase(CARD_FRONT, "Kâğıttakiyle karşılaştır", ::backOfCard, { scrollClick("Çözüm fotoğrafı") }),
        )

    @Test
    fun systemBackReturnsFromCaptureAndQuestionScreens() {
        initQuietWorkManager(context, IdleWorkerFactory)
        PermissionAnswers.allowNotifications()
        grantOnDevice(Manifest.permission.CAMERA)
        seedSolutions()
        seedCapture()

        verify(captureCases() + questionCases())
    }

    @Test
    fun systemBackReturnsFromCropToCorrection() {
        launchHome()
        editor()
        click("Kırp")
        shown("Soruları ayır")

        systemBack()

        shown("Düzeltme")
        waitGone("Soruları ayır")
        assertFalse(hasLeftApp())
    }

    @Test
    fun systemBackReturnsHomeFromSharedContent() {
        initQuietWorkManager(context, IdleWorkerFactory)
        PermissionAnswers.allowNotifications()
        ForeignSources().use { sources ->
            // PDF açılamasa da ekranın başlığı ve geri hareketi aynıdır.
            listOf(
                "1 fotoğraf geldi" to shareIntent("image/jpeg", sources.images(1)),
                "PDF’ten al" to shareIntent("application/pdf", listOf(Uri.parse("content://yok/deneme.pdf"))),
            ).forEach { (title, intent) ->
                launch(intent)
                shown(title)

                systemBack()

                shown(HOME)
                waitGone(title)
                assertFalse(title, hasLeftApp())
            }
        }
    }

    @Test
    fun systemBackFromExamMarkingAsksAndThenReturnsHome() {
        launchHome()
        scrollClick(HOME)
        click("Denemeyi başlat")
        click("Bitir")
        click("Denemeyi bitir")
        shown("Deneme bitti")

        systemBack()
        click("Kaydetmeden çık")

        shown(HOME)
        waitGone("Deneme bitti")
        assertFalse(hasLeftApp())
    }

    @Test
    @Covers("AKIS-32")
    fun systemBackFromHomeLeavesTheApp() {
        launchHome()

        systemBack()

        waitUntil { hasLeftApp() }
    }
}
