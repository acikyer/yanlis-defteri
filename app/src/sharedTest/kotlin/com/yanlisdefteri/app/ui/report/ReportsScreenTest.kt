package com.yanlisdefteri.app.ui.report

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.designReports
import com.yanlisdefteri.app.testing.weeklyReport
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ReportsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private fun show(
        name: String,
        state: ReportsUiState,
    ) = compose.captureScreen(name) {
        ReportsScreen(state, onBack = { events += "back" }, onOpen = { events += it.toString() }, onRetry = { events += "retry" })
    }

    private fun items() = designReports.mapIndexed { index, report -> ReportListItem(report, index, showYear = false) }

    @Test
    fun listsWeeksAndOpensTheTappedOne() {
        show("reports", ReportsUiState.Ready(items()))

        compose.onNodeWithText("Karneye dokununca açılır, oradan PDF yapılıp paylaşılır.").assertIsDisplayed()
        compose.onNodeWithContentDescription("21–27 Aralık, Bu hafta: 14 yanlış, 9 çözülen").performClick()
        compose.onNodeWithContentDescription("30 Kasım–6 Aralık, 3 hafta önce: 21 yanlış, 5 çözülen").performClick()
        compose.onNodeWithContentDescription("Geri").performClick()

        assertEquals(listOf("2026-12-21", "2026-11-30", "back"), events)
    }

    @Test
    fun manyWeeksScrollLazily() {
        val monday = LocalDate.of(2026, 12, 21)
        val many = (0 until 300).map { ReportListItem(weeklyReport(monday.minusWeeks(it.toLong())), it, showYear = true) }
        show("reports-many", ReportsUiState.Ready(many))

        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(300)

        compose.onNodeWithContentDescription("299 hafta önce", substring = true).assertIsDisplayed()
    }

    @Test
    fun emptyListExplainsWhereReportsComeFrom() {
        show("reports-empty", ReportsUiState.Ready(emptyList()))

        compose.onNodeWithText("Henüz karne yok").assertIsDisplayed()
    }

    @Test
    fun loadFailureCanBeRetried() {
        show("reports-failed", ReportsUiState.Failed)

        compose.onNodeWithText("Yeniden dene").performClick()

        assertEquals(listOf("retry"), events)
    }
}
