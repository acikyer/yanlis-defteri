package com.yanlisdefteri.app.e2e.topics // kural-muaf(KT_EMPTY_TEST): assert AppE2eTest.probe içindedir

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.e2e.AppE2eTest
import org.junit.Test
import org.junit.runner.RunWith

private const val SELECTED = "Zaten seçili olan seçili kalır"
private const val NOT_BUILT = "Hedef ekran uygulamada henüz yok; basınca uygulama kapanır"

@RunWith(AndroidJUnit4::class)
class TopicsDeadButtonE2eTest : AppE2eTest() {
    private fun openTopics() {
        launchHome()
        tab("Konular")
        waitText("3 ve üstü")
    }

    @Test
    fun topicMap() = probe(mapOf("Konular" to SELECTED, "Matematik" to SELECTED, "Soru ekle" to NOT_BUILT), ::openTopics)

    @Test
    fun ranking() =
        probe(emptyMap()) {
            openTopics()
            tap("Liste olarak gör")
            waitText("Yanlış konular")
        }

    @Test
    fun books() =
        probe(mapOf("Konular" to SELECTED, "Kitaplar" to SELECTED, "Soru ekle" to NOT_BUILT)) {
            openTopics()
            compose.onNode(hasText("Kitaplar") and isSelectable()).performClick()
            waitText("Deneme Defteri A")
        }
}
