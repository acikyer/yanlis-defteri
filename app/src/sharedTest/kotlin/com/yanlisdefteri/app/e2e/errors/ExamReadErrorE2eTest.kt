package com.yanlisdefteri.app.e2e.errors // kural-muaf(KT_EMPTY_TEST): doğrulama AppE2eTest beklemelerindedir

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.e2e.AppE2eTest
import com.yanlisdefteri.app.testing.Covers
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExamReadErrorE2eTest : AppE2eTest() {
    @Test
    @Covers("DEK-06")
    fun setupRetryReadsTheQuestionCountAgain() {
        launchHome()
        val repair = breakQuestionTable()
        click("Süreli deneme")
        waitText("Defter okunamadı.")
        absent("Defterde 3 var")

        repair()
        click("Yeniden dene")

        waitText("Defterde 3 var")
        waitGone("Defter okunamadı.")
    }

    @Test
    @Covers("DEN-08")
    fun examRetryOpensTheHalfFinishedExamAgain() {
        launchHome()
        click("Süreli deneme")
        waitText("Defterde 3 var")
        click("Denemeyi başlat")
        waitText("Soru 1")
        launchHome()
        val repair = breakQuestionTable()
        click("Süreli deneme")
        waitText("Deneme açılamadı.")

        repair()
        click("Yeniden dene")

        waitText("Bitir")
        waitText("Soru 1")
        waitGone("Deneme açılamadı.")
    }
}
