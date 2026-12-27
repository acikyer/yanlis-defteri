package com.yanlisdefteri.app.e2e.errors // kural-muaf(KT_EMPTY_TEST): doğrulama AppE2eTest beklemelerindedir

import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.e2e.AppE2eTest
import com.yanlisdefteri.app.testing.Covers
import org.junit.Test
import org.junit.runner.RunWith

private const val ERROR = "Sorular açılamadı"

@RunWith(AndroidJUnit4::class)
class TopicsReadErrorE2eTest : AppE2eTest() {
    private fun openBrokenTopics(): () -> Unit {
        val repair = breakSettings()
        launch()
        tab("Konular")
        waitText(ERROR)
        return repair
    }

    @Test
    @Covers("KON-05")
    fun topicMapRetryShowsTheMapAgain() {
        val repair = openBrokenTopics()
        absent("3 ve üstü")

        repair()
        click("Tekrar dene")

        waitText("3 ve üstü")
        waitGone(ERROR)
    }

    @Test
    @Covers("YAN-03")
    fun rankingRetryShowsTheRankedTopicsAgain() {
        val repair = openBrokenTopics()
        tap("Liste olarak gör")
        waitText("Yanlış konular")
        waitText(ERROR)

        repair()
        click("Tekrar dene")

        waitGone(ERROR)
        waitUntil { app.entries.any { compose.onAllNodesWithText(name(it)).fetchSemanticsNodes().isNotEmpty() } }
    }
}
