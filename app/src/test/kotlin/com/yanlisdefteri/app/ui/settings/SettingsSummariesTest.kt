package com.yanlisdefteri.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.paper.PaperSettings
import com.yanlisdefteri.app.report.WeeklyReport
import com.yanlisdefteri.app.review.ReviewSettings
import com.yanlisdefteri.app.testing.designReports
import com.yanlisdefteri.app.testing.fixtureToday
import com.yanlisdefteri.core.sheet.SheetLayout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class SettingsSummariesTest {
    @get:Rule
    val compose = createComposeRule()

    private val paper = MutableStateFlow(PaperSettings())
    private val review = MutableStateFlow(ReviewSettings(10, true, LocalTime.of(18, 0)))
    private val reports = MutableStateFlow<List<WeeklyReport>>(designReports)

    private fun show(sources: SettingsSummarySources) =
        compose.setContent {
            val subtitles = settingsSubtitles(sources)
            Column {
                Text(subtitles.layout ?: "düzen yok")
                Text(subtitles.goal ?: "hedef yok")
                Text(subtitles.reports ?: "karne yok")
            }
        }

    private fun sources() = SettingsSummarySources(paper, review, { reports }, { fixtureToday })

    private fun assertText(text: String) = compose.onNodeWithText(text).assertExists()

    @Test
    fun matchesTheDesignAndNamesTheLastCompletedWeek() {
        show(sources())

        assertText("İki sütun, karekod açık")
        assertText("Günde 10 soru, bildirim 18.00")
        assertText("Son karne 20 Aralık")
    }

    @Test
    fun followsEveryLayoutQrAndReminderValue() {
        show(sources())

        paper.value = PaperSettings(layout = SheetLayout.SOLUTION_SPACE, showQrCode = false)
        assertText("Çözüm boşluklu, karekod kapalı")
        paper.value = PaperSettings(layout = SheetLayout.CUTOUT)
        assertText("Kesilebilir, karekod açık")
        review.value = ReviewSettings(25, false, LocalTime.of(8, 5))
        assertText("Günde 25 soru, bildirim kapalı")
        review.value = ReviewSettings(5, true, LocalTime.of(8, 5))
        assertText("Günde 5 soru, bildirim 08.05")
    }

    @Test
    fun onlyTheRunningWeekMeansNoReportLine() {
        reports.value = designReports.take(1)

        show(sources())

        assertText("karne yok")
    }

    @Test
    fun unreadableSourceLeavesItsLineOut() {
        show(SettingsSummarySources(flow { throw IOException("okunamadı") }, review, { reports }, { fixtureToday }))

        assertText("düzen yok")
        assertText("Günde 10 soru, bildirim 18.00")
    }
}
