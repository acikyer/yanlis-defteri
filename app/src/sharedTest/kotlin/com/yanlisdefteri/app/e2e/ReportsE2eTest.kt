package com.yanlisdefteri.app.e2e

import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.testing.seed.Seed
import androidx.compose.ui.test.hasContentDescription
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
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

private const val THIS_WEEK = "Bu hafta: 3 yanlış, 3 çözülen"
private const val LAST_WEEK = "Geçen hafta: 4 yanlış, 1 çözülen"
private const val LIST = "Haftalık karneler"
private const val DETAIL = "Karneyi PDF yap"

/** Haftalık karneler gerçek Room kayıtlarından; haftalar testin koştuğu güne göre kurulur. */
@Suppress("TooManyFunctions") // Her test bir düğme ya da akıştır.
@RunWith(AndroidJUnit4::class)
@Seeded(Seed.EMPTY)
class ReportsE2eTest : SettingsE2eBase() {
    // Geçen hafta 4 yanlış 1 çözüm; bu hafta 3 yanlış 3 çözüm; zayıflar Üslü 4, Üçgenler 3, Kareköklü 2, Veri 1.
    private fun seedTwoWeeks() =
        runBlocking {
            val container = app.container
            val lastMonday = Weeks(app.today).lastMonday

            suspend fun answer(
                id: String,
                solved: Boolean,
            ) = checkNotNull(app.data.reviews.answer(id, solved, ReviewSource.CARD))
            suspend fun lastWeek(
                label: String,
                topic: String,
            ) = app.on(lastMonday.plusDays(1)) { container.addQuestion(label, topic) }
            val uslu = lastWeek("a", "mat.uslu-ifadeler")
            val ucgen = lastWeek("b", "mat.ucgenler")
            val veri = lastWeek("c", "mat.veri-analizi")
            val koklu = lastWeek("d", "mat.karekoklu-ifadeler")
            app.on(lastMonday.plusDays(2)) { answer(uslu, true) }
            // Bu haftanın kayıtları bugüne yazılır; pazartesi günü de aynı hafta kalır.
            answer(uslu, false)
            answer(uslu, false)
            answer(ucgen, false)
            answer(ucgen, false)
            answer(veri, false)
            answer(koklu, false)
            answer(koklu, false)
            container.addQuestion("e", "mat.uslu-ifadeler")
            container.addQuestion("f", "mat.uslu-ifadeler")
            container.addQuestion("g", "mat.ucgenler")
            answer(uslu, true)
            answer(ucgen, true)
            answer(veri, true)
            answer(veri, true)
        }

    private fun openList() {
        launchSettings()
        pressText(LIST)
    }

    private fun openThisWeek() {
        openList()
        pressDescription(THIS_WEEK)
        waitText(DETAIL)
    }

    @Test
    @Covers("KRL-01")
    fun backFromTheListReturnsToSettings() {
        openList()
        waitText("Henüz karne yok")

        pressDescription("Geri")

        waitText("Yapay zekâ bağlantısı")
    }

    @Test
    @Covers("KRL-02", "KRN-01")
    fun eachRowOpensItsOwnWeekAndBackReturnsToTheList() {
        seedTwoWeeks()
        openList()

        pressDescription(LAST_WEEK)

        waitText(rangeText(Weeks(app.today).lastMonday, withYear = true))
        compose.onNodeWithContentDescription("Bu karne: 4").assertExists()
        pressDescription("Geri")
        await(hasContentDescription(THIS_WEEK, substring = true))
        compose.onNodeWithText(DETAIL).assertDoesNotExist()
        pressDescription(THIS_WEEK)
        waitText(rangeText(Weeks(app.today).thisMonday, withYear = true))
    }

    @Test
    @Covers("AKIS-25")
    fun reportCountsWeakTopicsAndDifferenceMatchTheSampleExactly() {
        seedTwoWeeks()

        openThisWeek()

        compose.onNodeWithText("Geçen haftadan 1 yanlış az, 2 çözüm fazla").assertExists()
        listOf("Bu hafta: 3", "Geçen hafta: 4", "Bu hafta: 3", "Geçen hafta: 1").forEach {
            await(hasContentDescription(it))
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

        pressDescription("Üçgenler, 3 yanlış")

        waitText("3 ve üstü")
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
        override("reportDependencies", ReportDependencies(source, real.exporter, real.today))
    }

    @Test
    @Covers("KRL-03")
    fun retryOnTheListReadsAgain() {
        seedTwoWeeks()
        breakableSource()
        failing = true
        openList()
        waitText("Karne açılamadı")

        failing = false
        pressText("Yeniden dene")

        await(hasContentDescription(THIS_WEEK, substring = true))
        await(hasContentDescription(LAST_WEEK, substring = true))
    }

    @Test
    @Covers("KRN-05")
    fun retryOnAReportReadsAgain() {
        seedTwoWeeks()
        breakableSource()
        openList()
        await(hasContentDescription(THIS_WEEK, substring = true))
        failing = true
        pressDescription(THIS_WEEK)
        waitText("Karne açılamadı")

        failing = false
        pressText("Yeniden dene")

        waitText(DETAIL)
        compose.onNodeWithText("Geçen haftadan 1 yanlış az, 2 çözüm fazla").assertExists()
    }
}
