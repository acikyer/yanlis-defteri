package com.yanlisdefteri.app.ui.tagging

import com.yanlisdefteri.app.testing.Covers
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InfoNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun open(gateway: FakeTaggingGateway = FakeTaggingGateway()) = TaggingTestHost(compose, gateway).open()

    @Test
    @Covers("SOR-01")
    fun sor01BackReturnsToPreviousScreen() {
        val host = open()

        compose.onNodeWithContentDescription("Geri").performClick()

        compose.onNodeWithText(HOME_TEXT).assertIsDisplayed()
        assertTrue(host.gateway.saved.isEmpty())
    }

    @Test
    fun sor01BackWithUnsavedChangeAsksBeforeLeaving() {
        val host = open()
        host.scrollAndTap("İşlem hatası")

        compose.onNodeWithContentDescription("Geri").performClick()
        compose.onNodeWithText("Kaydetmeden çıkılsın mı?").assertIsDisplayed()
        host.tap("Vazgeç")
        compose.onNodeWithText("Soru bilgisi").assertIsDisplayed()
        host.systemBack()
        host.tap("Kaydetmeden çık")

        compose.onNodeWithText(HOME_TEXT).assertIsDisplayed()
        assertTrue(host.gateway.saved.isEmpty())
    }

    @Test
    fun sor02ShareSendsQuestionId() {
        val host = open()

        compose.onNodeWithContentDescription("Paylaş").performClick()

        assertEquals(listOf("q5"), host.shared)
    }

    @Test
    @Covers("SOR-03", "SOR-04", "SOR-05")
    fun sor03To06LessonRowsOpenLessonPage() {
        val host = open()

        listOf("Ders", "Konu", "Soru tipi", "Zorluk").forEach { row ->
            host.tap(row)
            compose.onNodeWithText("Ders ve konu").assertIsDisplayed()
            host.systemBack()
            compose.onNodeWithText("Soru bilgisi").assertIsDisplayed()
        }
    }

    @Test
    @Covers("SOR-06")
    fun sor06ChangingDifficultyClearsCheckBadge() {
        val host = open()
        compose.onNodeWithText("Kontrol et", substring = true, useUnmergedTree = true).assertIsDisplayed()

        host.tap("Zorluk")
        host.scrollAndTap("Zor")
        host.tap("Tamam")

        compose.onAllNodesWithText("Kontrol et", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithText("Zor").assertExists()
    }

    @Test
    @Covers("SOR-07", "SOR-08", "SOR-09")
    fun sor07To09BookRowsOpenBookPage() {
        val host = open()

        listOf("Kitap", "Test", "Soru no").forEach { row ->
            host.scrollAndTap(row)
            compose.onNodeWithText("Kitap ve test").assertIsDisplayed()
            host.systemBack()
            compose.onNodeWithText("Soru bilgisi").assertIsDisplayed()
        }
    }

    @Test
    fun sor02DoubleTapSharesOnce() {
        val host = open()
        host.leaveOnExit = true

        tapTwice(compose.onNodeWithContentDescription("Paylaş"))

        assertEquals(listOf("q5"), host.shared)
    }

    @Test
    fun sor15DoubleTapOpensCameraOnce() {
        val host = open()
        host.leaveOnExit = true
        host.scrollAndTap("Çözümü ekle")

        tapTwice(compose.onNodeWithText("Fotoğraf çek"))

        assertEquals(1, host.cameraRequests)
    }

    private fun tapTwice(node: SemanticsNodeInteraction) {
        val click = node.fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnUiThread { repeat(2) { click() } }
        compose.waitForIdle()
    }
}
