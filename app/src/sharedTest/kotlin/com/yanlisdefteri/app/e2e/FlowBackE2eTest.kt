package com.yanlisdefteri.app.e2e

import android.Manifest
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.e2e.paper.PaperE2eTest
import com.yanlisdefteri.app.testing.system.grantOnDevice
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

private const val HOME = "Süreli deneme"
private const val NOTEBOOK = "6 soru"
private const val SETTINGS = "Yapay zekâ bağlantısı"
private const val TOPICS = "3 ve üstü"
private const val PAPER = "Önizle"
private const val REPORTS = "Karneye dokununca açılır, oradan PDF yapılıp paylaşılır."

/** [reach] önceki ekrana götürür, [open] hedefi açar; [confirm] geri hareketinin sorduğu onaydır. */
private class BackCase(
    val previous: String,
    val arrived: String,
    val reach: () -> Unit,
    val open: () -> Unit,
    val confirm: String? = null,
)

// AKIS-32 için kamera, galeri, sıra, sonuç, düzenleme, kırpma ve soru bilgisi satırları eksik; bu yüzden Covers yok.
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
            BackCase(TOPICS, "Yanlış konular", ::topics, { tap("Liste olarak gör") }),
            BackCase(PAPER, "Kâğıt ayarları", ::paper, { tap("Başlık, tarih ve logo") }),
            BackCase(PAPER, "Önizleme", ::paper, { click(PAPER) }),
        )

    @Test
    fun systemBackReturnsToThePreviousScreen() {
        grantOnDevice(Manifest.permission.CAMERA)
        val cases = tabCases() + homeCases() + settingsCases() + notebookCases() + topicAndPaperCases()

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
    }

    @Test
    fun systemBackFromHomeLeavesTheApp() {
        launchHome()

        systemBack()

        waitUntil { hasLeftApp() }
    }
}
