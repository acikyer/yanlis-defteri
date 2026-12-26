package com.yanlisdefteri.app.ui.report

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.weeklyReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReportScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()
    private val actions =
        ReportActions(
            onBack = { events += "back" },
            onShare = { events += "share" },
            onMakePdf = { events += "pdf" },
            onTopicClick = { events += it },
            onRetry = { events += "retry" },
        )

    private fun show(
        name: String,
        state: ReportUiState,
    ) = compose.captureScreen(name) { ReportScreen(state, actions) }

    private fun ready(
        export: ExportStatus = ExportStatus(),
        content: ReportContent = ReportContent.Ready(weeklyReport(), 0),
    ) = ReportUiState(content, export)

    @Test
    fun showsTheWeekAndEveryControlWorks() {
        val files = show("report", ready())

        compose.onNodeWithText("Haftalık karne").assertIsDisplayed()
        compose.onNodeWithText("21–27 Aralık 2026").assertIsDisplayed()
        compose.onNodeWithText("Geçen haftadan 4 yanlış az, 3 çözüm fazla").assertIsDisplayed()
        compose.onNodeWithContentDescription("Bu hafta: 14").assertIsDisplayed()
        compose.onNodeWithContentDescription("Geçen hafta: 18").assertIsDisplayed()
        compose.onNodeWithContentDescription("Geri").performClick()
        compose.onNodeWithContentDescription("PDF olarak paylaş").performClick()
        compose.onNodeWithText("Karneyi PDF yap").performClick()
        compose.onNodeWithContentDescription("Olasılık, 5 yanlış").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Üslü İfadeler, 3 yanlış").performScrollTo().performClick()

        assertEquals(listOf("back", "share", "pdf", "Olasılık", "Üslü İfadeler"), events)
        assertTrue(files.all { it.length() > 0 })
    }

    @Test
    fun buttonsAreOffWhileThePdfIsPrepared() {
        show("report-busy", ready(ExportStatus(busy = true)))

        compose.onNodeWithText("PDF hazırlanıyor…").assertIsDisplayed()
        compose.onNodeWithText("Karneyi PDF yap").assertIsNotEnabled()
        compose.onNodeWithContentDescription("PDF olarak paylaş").assertIsNotEnabled()
    }

    @Test
    fun saveFailureIsVisible() {
        show("report-failed-save", ready(ExportStatus(message = com.yanlisdefteri.app.R.string.report_save_failed)))

        compose.onNodeWithText("PDF kaydedilemedi. Başka bir yer seçip yeniden dene.").assertIsDisplayed()
        compose.onNodeWithText("Karneyi PDF yap").assertIsEnabled()
    }

    @Test
    fun weekWithoutPreviousTopicsOrCounts() {
        val report = weeklyReport(newMistakes = 0, solved = 0, topics = emptyList(), previous = null)

        show("report-empty", ready(content = ReportContent.Ready(report, 0)))

        compose.onNodeWithText("Bu hafta yeni yanlış da tekrarda çözülen soru da yok").assertIsDisplayed()
        compose.onNodeWithText("Bu haftanın karnesinde zayıf konu yok.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Geçen hafta: 0").assertDoesNotExist()
    }

    @Test
    fun largeCountsKeepBothBars() {
        val report = weeklyReport(newMistakes = 123_456, solved = 1)

        show("report-large", ready(content = ReportContent.Ready(report, 0)))

        compose.onNodeWithContentDescription("Bu hafta: 123456").assertIsDisplayed()
        compose.onNodeWithContentDescription("Geçen hafta: 18").assertIsDisplayed()
    }

    @Test
    fun missingWeekExplainsItselfWithoutPdfButtons() {
        show("report-not-found", ready(content = ReportContent.NotFound))

        compose.onNodeWithText("Karne bulunamadı").assertIsDisplayed()
        compose.onNodeWithText("Karneyi PDF yap").assertDoesNotExist()
        compose.onNodeWithContentDescription("PDF olarak paylaş").assertDoesNotExist()
    }

    @Test
    fun doubleSizedTextStillReachesEveryControl() {
        compose.captureScreen("report-large-font") {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                ReportScreen(ready(), actions)
            }
        }

        compose.onNodeWithText("Karneyi PDF yap").assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("Üslü İfadeler, 3 yanlış").performScrollTo().performClick()
        assertEquals(listOf("pdf", "Üslü İfadeler"), events)
    }

    @Test
    fun loadFailureCanBeRetried() {
        show("report-load-failed", ready(content = ReportContent.Failed))

        compose.onNodeWithText("Yeniden dene").performClick()

        assertEquals(listOf("retry"), events)
    }
}
