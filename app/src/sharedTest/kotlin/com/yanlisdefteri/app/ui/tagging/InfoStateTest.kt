package com.yanlisdefteri.app.ui.tagging

import com.yanlisdefteri.app.testing.Covers
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.processing.LabelProblem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class InfoStateTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun open(gateway: FakeTaggingGateway = FakeTaggingGateway()) = TaggingTestHost(compose, gateway).open()

    private fun at(days: Long) = ReviewStatus.NextReview(LocalDate.now().plusDays(days))

    @Test
    fun unreadableSolutionPhotoIsExplained() {
        val host = open(FakeTaggingGateway(SAMPLE_INFO.copy(solutionPath = "/yok/cozum.jpg")))

        host.scrollAndTap("Çözümü gör")

        compose.waitUntil { compose.onAllNodesWithText("Fotoğraf açılamadı.").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun explanationAndEmptyValuesMatchPendingLabel() {
        open(FakeTaggingGateway(QuestionInfo(labelPending = true, lowQuality = true)))

        compose.onNodeWithText("Etiket internet bekliyor. İstersen elle de doldurabilirsin.").assertIsDisplayed()
        compose.onNodeWithText("Fotoğrafın kalitesi düşük.").assertIsDisplayed()
        compose.onAllNodesWithText("Seçilmedi").assertCountEquals(5)
        compose.onAllNodesWithText("Yok").assertCountEquals(2)
    }

    @Test
    fun explanationNamesTheReasonTheLabelIsWaiting() {
        open(FakeTaggingGateway(QuestionInfo(labelPending = true, labelProblem = LabelProblem.REJECTED)))

        compose
            .onNodeWithText(
                "Yapay zekâ ayarı kabul edilmedi, Ayarlar'dan adres, anahtar ve modeli kontrol et. " +
                    "İstersen elle de doldurabilirsin.",
            ).assertIsDisplayed()
    }

    @Test
    fun reviewStatusIsWrittenRelativeToToday() {
        val gateway = FakeTaggingGateway(SAMPLE_INFO.copy(reviewStatus = at(0)))
        open(gateway)

        listOf(at(0) to "Bugün tekrar", at(1) to "Yarın tekrar", at(5) to "5 gün sonra tekrar").forEach { (status, text) ->
            gateway.info.value = SAMPLE_INFO.copy(reviewStatus = status)
            compose.onNodeWithText(text).assertIsDisplayed()
        }
        gateway.info.value = SAMPLE_INFO.copy(reviewStatus = ReviewStatus.Learned)
        compose.onNodeWithText("Öğrenildi").assertIsDisplayed()
    }

    @Test
    @Covers("SOR-23")
    fun loadFailureCanBeRetried() {
        val gateway = FakeTaggingGateway().apply { loadFails = true }
        val host = open(gateway)
        compose.onNodeWithText("Soru açılamadı").assertIsDisplayed()

        gateway.loadFails = false
        host.tap("Yeniden dene")

        compose.onNodeWithText("Matematik").assertIsDisplayed()
    }

    @Test
    fun missingQuestionIsExplained() {
        open(FakeTaggingGateway(initial = null))

        compose.onNodeWithText("Soru bulunamadı").assertIsDisplayed()
    }
}
