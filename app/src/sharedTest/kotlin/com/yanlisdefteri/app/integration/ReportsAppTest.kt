package com.yanlisdefteri.app.integration

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.report.WeeklyReportSource
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.ui.report.ReportDependencies
import com.yanlisdefteri.data.db.ReviewSource
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

private const val THIS_WEEK = "Bu hafta: 3 yanlış, 3 çözülen"
private const val LAST_WEEK = "Geçen hafta: 4 yanlış, 1 çözülen"
private const val LIST = "Haftalık karneler"
private const val DETAIL = "Karneyi PDF yap"

/** Haftalık karneler gerçek Room kayıtlarından; saat 23 Aralık 2026 çarşamba. */
@Suppress("TooManyFunctions") // Her test bir düğme ya da akıştır.
@RunWith(AndroidJUnit4::class)
class ReportsAppTest {
    @get:Rule(order = 0)
    val keyStore = FakeAndroidKeyStore()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val app by lazy { RealApp(compose) }

    @After
    fun tearDown() = app.close()

    /**
     * Geçen hafta: 4 yeni yanlış, 1 çözüm. Bu hafta: 3 yeni yanlış, 3 farklı çözüm.
     * Bu haftanın zayıfları: Üslü 4 (2 yeni + 2 hata), Üçgenler 3 (1 + 2), Kareköklü 2 (2 hata), Veri 1 (1 hata).
     */
    private fun seedTwoWeeks() =
        runBlocking {
            val container = app.container
            val reviews = container.data.reviews

            suspend fun answer(
                id: String,
                solved: Boolean,
            ) = checkNotNull(reviews.answer(id, solved, ReviewSource.CARD))
            app.clock.moveTo("2026-12-15")
            val uslu = container.addQuestion("a", "mat.uslu-ifadeler")
            val ucgen = container.addQuestion("b", "mat.ucgenler")
            val veri = container.addQuestion("c", "mat.veri-analizi")
            val koklu = container.addQuestion("d", "mat.karekoklu-ifadeler")
            app.clock.moveTo("2026-12-16")
            answer(uslu, true)
            app.clock.moveTo("2026-12-21")
            answer(uslu, false)
            answer(uslu, false)
            answer(ucgen, false)
            answer(ucgen, false)
            answer(veri, false)
            answer(koklu, false)
            answer(koklu, false)
            app.clock.moveTo("2026-12-22")
            container.addQuestion("e", "mat.uslu-ifadeler")
            container.addQuestion("f", "mat.uslu-ifadeler")
            container.addQuestion("g", "mat.ucgenler")
            answer(uslu, true)
            answer(ucgen, true)
            answer(veri, true)
            answer(veri, true)
            app.clock.moveTo("2026-12-23")
        }

    private fun openList() {
        app.launch()
        app.openSettings()
        app.click(LIST)
    }

    private fun openThisWeek() {
        openList()
        app.tap(THIS_WEEK)
        app.waitFor(DETAIL)
    }

    @Test
    @Covers("KRL-01")
    fun backFromTheListReturnsToSettings() {
        openList()
        app.waitFor("Henüz karne yok")

        app.tap("Geri")

        app.waitFor("Yapay zekâ bağlantısı")
    }

    @Test
    @Covers("KRL-02", "KRN-01")
    fun eachRowOpensItsOwnWeekAndBackReturnsToTheList() {
        seedTwoWeeks()
        openList()

        app.tap(LAST_WEEK)

        app.waitFor("14–20 Aralık 2026")
        compose.onNodeWithContentDescription("Bu karne: 4").assertExists()
        app.tap("Geri")
        app.await(hasContentDescription(THIS_WEEK, substring = true))
        compose.onNodeWithText(DETAIL).assertDoesNotExist()
        app.tap(THIS_WEEK)
        app.waitFor("21–27 Aralık 2026")
    }

    @Test
    @Covers("AKIS-25")
    fun reportCountsWeakTopicsAndDifferenceMatchTheSampleExactly() {
        seedTwoWeeks()

        openThisWeek()

        compose.onNodeWithText("Geçen haftadan 1 yanlış az, 2 çözüm fazla").assertExists()
        listOf("Bu hafta: 3", "Geçen hafta: 4", "Bu hafta: 3", "Geçen hafta: 1").forEach {
            app.await(hasContentDescription(it))
        }
        listOf("Üslü İfadeler, 4 yanlış", "Üçgenler, 3 yanlış", "Kareköklü İfadeler, 2 yanlış").forEach {
            compose.onNodeWithContentDescription(it).performScrollTo().assertExists()
        }
        compose.onNodeWithContentDescription("Veri Analizi", substring = true).assertDoesNotExist()
    }

    @Test
    @Covers("KRN-03")
    fun weakTopicOpensTheTopicMap() {
        seedTwoWeeks()
        openThisWeek()

        app.tap("Üçgenler, 3 yanlış")

        app.waitFor("3 ve üstü")
        compose.onNodeWithText(DETAIL).assertDoesNotExist()
    }

    private var failing = false

    /** Gerçek kaynak; yalnız [failing] iken okuma hatası verir. */
    private fun breakableSource() {
        val real = app.container.reportDependencies
        val source =
            WeeklyReportSource {
                flow {
                    if (failing) throw IOException("okunamadı")
                    emitAll(real.source.reports())
                }
            }
        app.override("reportDependencies", ReportDependencies(source, real.exporter, real.today))
    }

    @Test
    @Covers("KRL-03")
    fun retryOnTheListReadsAgain() {
        seedTwoWeeks()
        breakableSource()
        failing = true
        openList()
        app.waitFor("Karne açılamadı")

        failing = false
        app.click("Yeniden dene")

        app.await(hasContentDescription(THIS_WEEK, substring = true))
        app.await(hasContentDescription(LAST_WEEK, substring = true))
    }

    @Test
    @Covers("KRN-05")
    fun retryOnAReportReadsAgain() {
        seedTwoWeeks()
        breakableSource()
        openList()
        app.await(hasContentDescription(THIS_WEEK, substring = true))
        failing = true
        app.tap(THIS_WEEK)
        app.waitFor("Karne açılamadı")

        failing = false
        app.click("Yeniden dene")

        app.waitFor(DETAIL)
        compose.onNodeWithText("Geçen haftadan 1 yanlış az, 2 çözüm fazla").assertExists()
    }
}
