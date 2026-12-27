package com.yanlisdefteri.app.ui.tagging

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InfoSaveTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun open(gateway: FakeTaggingGateway = FakeTaggingGateway()) = TaggingTestHost(compose, gateway).open()

    @Test
    fun sor13SaveStoresTagsAndReturns() {
        val host = open()

        host.tap("Kaydet")

        assertEquals(SAMPLE_TAGS to false, host.gateway.saved.single())
        compose.onNodeWithText(HOME_TEXT).assertIsDisplayed()
    }

    @Test
    fun sor13SaveIsDisabledWhileSavingAndBackWaits() {
        val host = open()
        val gate = CompletableDeferred<Unit>()
        host.gateway.gate = gate

        host.tap("Kaydet")
        compose.onNodeWithText("Kaydet").assertIsNotEnabled()
        host.systemBack()
        compose.onNodeWithText("Soru bilgisi").assertIsDisplayed()
        compose.runOnUiThread { gate.complete(Unit) }
        compose.waitForIdle()

        assertEquals(1, host.gateway.saved.size)
        compose.onNodeWithText(HOME_TEXT).assertIsDisplayed()
    }

    @Test
    fun sor13SaveFailureIsShownAndCanBeRetried() {
        val host = open()
        host.gateway.writeFails = true

        host.tap("Kaydet")
        compose.onNodeWithText("Kaydedilemedi. Yeniden dene.").assertIsDisplayed()
        host.gateway.writeFails = false
        host.tap("Kaydet")

        compose.onNodeWithText(HOME_TEXT).assertIsDisplayed()
    }

    @Test
    fun sor14DeleteAsksThenRemovesAndReturns() {
        val host = open()

        host.scrollAndTap("Soruyu sil")
        host.tap("Vazgeç")
        assertEquals(0, host.gateway.deleted)
        host.scrollAndTap("Soruyu sil")
        host.tap("Sil")

        assertEquals(1, host.gateway.deleted)
        compose.onNodeWithText(HOME_TEXT).assertIsDisplayed()
    }

    @Test
    fun sor20DeleteFailureIsShownAndScreenStays() {
        val host = open()
        host.gateway.writeFails = true

        host.scrollAndTap("Soruyu sil")
        host.tap("Sil")

        compose.onNodeWithText("Soru silinemedi. Yeniden dene.").assertIsDisplayed()
        compose.onNodeWithText("Soru bilgisi").assertIsDisplayed()
    }

    @Test
    fun sor13FieldsAreLockedWhileSaving() {
        val host = open()
        host.gateway.gate = CompletableDeferred()

        host.tap("Kaydet")

        listOf("Ders", "Kitap", "İşlem hatası", "Öğretmene sor", "Çözümü ekle", "Soruyu sil").forEach {
            compose.onNodeWithText(it).assertIsNotEnabled()
        }
    }
}
