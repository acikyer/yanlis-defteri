package com.yanlisdefteri.app.ui.report

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.report.ReportExporter
import com.yanlisdefteri.app.report.WeeklyReport
import com.yanlisdefteri.app.report.WeeklyReportSource
import com.yanlisdefteri.app.testing.designReports
import com.yanlisdefteri.app.testing.fixtureToday
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.IOException
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ReportNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private class FakeExporter : ReportExporter {
        val saved = mutableListOf<Pair<LocalDate, Uri>>()
        var failure: Exception? = null
        var gate: CompletableDeferred<Unit>? = null
        var name: String? = "haftalik-karne-2026-12-14.pdf"

        override suspend fun save(
            target: Uri,
            today: LocalDate,
            report: suspend () -> WeeklyReport,
        ): String? {
            gate?.await()
            failure?.let { throw it }
            saved += report().weekStart to target
            return name
        }

        override suspend fun shareIntent(
            report: WeeklyReport,
            today: LocalDate,
        ): Intent {
            failure?.let { throw it }
            return Intent("com.yanlisdefteri.test.SHARE").putExtra("week", report.weekStart.toString())
        }
    }

    private val exporter = FakeExporter()
    private val reports = MutableStateFlow(designReports)
    private val topics = mutableListOf<String>()
    private lateinit var navigation: NavHostController

    @Composable
    private fun Graph(
        source: WeeklyReportSource,
        start: Any,
    ) {
        navigation = rememberNavController()
        YanlisDefteriTheme {
            NavHost(navigation, startDestination = start) {
                reportGraph(
                    ReportDependencies(source, exporter) { fixtureToday },
                    onBack = { navigation.popBackStack() },
                    onOpenReport = { navigation.navigate(it) },
                    onTopicClick = { topics += it },
                )
            }
        }
    }

    private fun start(
        route: Any = ReportRoute("2026-12-14"),
        source: WeeklyReportSource = WeeklyReportSource { reports },
    ) = compose.setContent { Graph(source, route) }

    private fun pickDocument(uri: Uri?) {
        val shadow = shadowOf(compose.activity)
        val request = shadow.nextStartedActivityForResult
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, request.intent.action)
        assertEquals("application/pdf", request.intent.type)
        assertEquals("haftalik-karne-2026-12-14.pdf", request.intent.getStringExtra(Intent.EXTRA_TITLE))
        val result = if (uri == null) Activity.RESULT_CANCELED else Activity.RESULT_OK
        compose.runOnUiThread { shadow.receiveResult(request.intent, result, uri?.let { Intent().setData(it) }) }
        compose.waitForIdle()
    }

    @Test
    fun listRowOpensThatWeekAndBackReturns() {
        start(ReportsRoute)

        compose.onNodeWithContentDescription("14–20 Aralık, Geçen hafta: 18 yanlış, 6 çözülen").performClick()
        compose.onNodeWithText("14–20 Aralık 2026").assertExists()
        compose.onNodeWithContentDescription("Olasılık, 5 yanlış").performClick()
        compose.onNodeWithContentDescription("Geri").performClick()

        compose.onNodeWithText("Haftalık karneler").assertExists()
        assertEquals(listOf("Olasılık"), topics)
    }

    @Test
    fun recreatedRouteLoadsTheSameWeek() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { Graph({ reports }, ReportsRoute) }
        compose.runOnUiThread { navigation.navigate(ReportRoute("2026-11-30")) }
        compose.onNodeWithText("30 Kasım–6 Aralık 2026").assertExists()

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("30 Kasım–6 Aralık 2026").assertExists()
    }

    @Test
    fun unknownWeekAndBrokenTextShowNotFound() {
        start(ReportRoute("2020-01-06"))
        compose.onNodeWithText("Karne bulunamadı").assertExists()

        compose.runOnUiThread { navigation.navigate(ReportRoute("bozuk")) }

        compose.onNodeWithText("Karne bulunamadı").assertExists()
    }

    @Test
    fun savesToTheChosenDocumentAndSaysSo() {
        start()
        val target = Uri.parse("content://ornek.test/belge/1")

        compose.onNodeWithText("Karneyi PDF yap").performClick()
        pickDocument(target)

        compose.onNodeWithText("haftalik-karne-2026-12-14.pdf kaydedildi.").assertExists()
        assertEquals(listOf(LocalDate.of(2026, 12, 14) to target), exporter.saved)
    }

    @Test
    fun unknownDocumentNameFallsBackToTheGeneralText() {
        start()
        exporter.name = null

        compose.onNodeWithText("Karneyi PDF yap").performClick()
        pickDocument(Uri.parse("content://ornek.test/belge/1"))

        compose.onNodeWithText("PDF kaydedildi.").assertExists()
    }

    @Test
    fun cancelledPickerSavesNothing() {
        start()

        compose.onNodeWithText("Karneyi PDF yap").performClick()
        pickDocument(null)

        assertEquals(emptyList<Pair<LocalDate, Uri>>(), exporter.saved)
        compose.onNodeWithText("kaydedildi.", substring = true).assertDoesNotExist()
    }

    @Test
    fun saveErrorIsShownAndTheButtonComesBack() {
        start()
        exporter.gate = CompletableDeferred()
        exporter.failure = IOException("Disk dolu")

        compose.onNodeWithText("Karneyi PDF yap").performClick()
        pickDocument(Uri.parse("content://ornek.test/belge/2"))
        compose.onNodeWithText("PDF hazırlanıyor…").assertExists()
        compose.runOnUiThread { checkNotNull(exporter.gate).complete(Unit) }

        compose.onNodeWithText("PDF kaydedilemedi. Başka bir yer seçip yeniden dene.").assertExists()
        compose.onNodeWithText("Karneyi PDF yap").performClick()
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, shadowOf(compose.activity).nextStartedActivityForResult.intent.action)
    }

    @Test
    fun shareStartsTheShareWindowOnce() {
        start()

        compose.onNodeWithContentDescription("PDF olarak paylaş").performClick()
        compose.waitForIdle()

        val started = shadowOf(compose.activity).nextStartedActivity
        assertEquals("2026-12-14", started.getStringExtra("week"))
        assertEquals(null, shadowOf(compose.activity).nextStartedActivity)
    }

    @Test
    fun shareFailureIsShown() {
        start()
        exporter.failure = ActivityNotFoundException("yok")

        compose.onNodeWithContentDescription("PDF olarak paylaş").performClick()

        compose.onNodeWithText("PDF paylaşılamadı. Yeniden dene.").assertExists()
    }

    @Test
    fun brokenSourceCanBeRetried() {
        var attempts = 0
        start(
            ReportsRoute,
            {
                flow {
                    if (attempts++ == 0) throw IOException("okunamadı")
                    emit(designReports)
                }
            },
        )

        compose.onNodeWithText("Yeniden dene").performClick()

        compose.onNodeWithText("21–27 Aralık").assertDoesNotExist()
        compose.onNodeWithContentDescription("21–27 Aralık, Bu hafta: 14 yanlış, 9 çözülen").assertExists()
    }
}
