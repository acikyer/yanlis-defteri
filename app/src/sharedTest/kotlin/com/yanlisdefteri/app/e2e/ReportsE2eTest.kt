package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.report.WeeklyReportSource
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.ui.report.ReportDependencies
import com.yanlisdefteri.data.db.ReviewSource
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

private const val THIS_WEEK = "Bu hafta: 3 yanlış, 2 çözülen"
private const val LAST_WEEK = "Geçen hafta: 5 yanlış, 1 çözülen"
private const val LIST = "Haftalık karneler"
private const val DETAIL = "Karneyi PDF yap"

/** Haftalık karneler gerçek Room kayıtlarından; haftalar testin koştuğu güne göre kurulur. */
@Suppress("TooManyFunctions") // Her test bir düğme ya da akıştır.
@RunWith(AndroidJUnit4::class)
@Seeded(Seed.EMPTY)
class ReportsE2eTest : SettingsE2eBase() {
    // Geçen hafta 5 yanlış 1 çözüm; bu hafta 3 yanlış 2 çözüm; zayıflar Üslü 4, Üçgenler 3, Kareköklü 2, Veri 1.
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
            lastWeek("h", "mat.veri-analizi")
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
            // Aynı sorunun ikinci çözümü sayıyı artırmaz.
            answer(ucgen, true)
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
        compose.onNodeWithContentDescription("Bu karne: 5").assertExists()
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

        compose.onNodeWithText("Geçen haftadan 2 yanlış az, 1 çözüm fazla").assertExists()
        // Yukarıdan aşağıya: her sayı kendi başlığının altında, zayıf konular çoktan aza.
        val order =
            listOf(
                hasText("Yeni yanlış"),
                hasContentDescription("Bu hafta: 3"),
                hasContentDescription("Geçen hafta: 5"),
                hasText("Tekrarda çözülen"),
                hasContentDescription("Bu hafta: 2"),
                hasContentDescription("Geçen hafta: 1"),
                hasText("En zayıf üç konu"),
                hasContentDescription("Üslü İfadeler, 4 yanlış"),
                hasContentDescription("Üçgenler, 3 yanlış"),
                hasContentDescription("Kareköklü İfadeler, 2 yanlış"),
            )
        val tops = order.map { compose.onNode(it).fetchSemanticsNode().positionInRoot.y }
        assertEquals(tops.distinct().sorted(), tops)
        compose.onNodeWithContentDescription("Veri Analizi", substring = true).assertDoesNotExist()
    }

    @Test
    @Covers("KRN-03")
    fun weakTopicOpensTheNotebookFilteredToThatTopic() {
        seedTwoWeeks()
        openThisWeek()

        pressDescription("Üçgenler, 3 yanlış")

        waitText("2 soru gösteriliyor, toplam 8")
        compose.onNodeWithText(DETAIL).assertDoesNotExist()
        pressText("Sık liste")
        await(hasContentDescription("Üçgenler seç"))
        compose.onAllNodesWithContentDescription("Üçgenler seç").assertCountEquals(2)
        listOf("Üslü İfadeler", "Kareköklü İfadeler", "Veri Analizi").forEach {
            compose.onNodeWithContentDescription("$it seç").assertDoesNotExist()
        }
        pressDescription("Süz")
        waitText("2 soruyu göster")
        compose.onNode(hasText("Konu") and hasText("Üçgenler") and hasClickAction()).assertExists()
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
        compose.onNodeWithText("Geçen haftadan 2 yanlış az, 1 çözüm fazla").assertExists()
    }
}
