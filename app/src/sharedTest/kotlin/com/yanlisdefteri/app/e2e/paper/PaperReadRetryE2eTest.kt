package com.yanlisdefteri.app.e2e.paper // kural-muaf(KT_EMPTY_TEST): assert waitText ve waitUntil içindedir

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Bozuk ayar dosyası gerçek bir okuma hatasıdır; dosya silinince yeniden deneme okur. */
@RunWith(AndroidJUnit4::class)
class PaperReadRetryE2eTest : PaperE2eTest() {
    private fun openPaperWithBrokenSettings(): File {
        app.container.paper.draft
            .add(ids(app.entries.take(2)))
        val settings = File(context.filesDir, "datastore/settings.preferences_pb")
        settings.parentFile?.mkdirs()
        settings.writeBytes(byteArrayOf(-1, -1, -1, -1))
        launch()
        tab("A4")
        waitUntil { compose.onAllNodesWithText("Yeniden dene").fetchSemanticsNodes().isNotEmpty() }
        return settings
    }

    @Test
    @Covers("KAG-11")
    fun retryOnThePaperReadsAgain() {
        val settings = openPaperWithBrokenSettings()

        check(settings.delete())
        // Sıra ve ayar hataları ayrı düğme gösterir; ikisi de aynı yeniden okumayı yapar.
        compose.onAllNodesWithText("Yeniden dene").onFirst().performClick()

        waitText("2 soru seçili")
        waitUntil { rowNames().size == 2 }
        waitGone("Yeniden dene")
    }

    @Test
    @Covers("AYK-12")
    fun retryOnThePaperSettingsReadsAgain() {
        val settings = openPaperWithBrokenSettings()
        tap("Başlık, tarih ve logo")
        waitDescription("Geri")
        waitText("Yeniden dene")
        absent("Tarih")

        check(settings.delete())
        click("Yeniden dene")

        waitText("Tarih")
        waitGone("Yeniden dene")
    }
}
