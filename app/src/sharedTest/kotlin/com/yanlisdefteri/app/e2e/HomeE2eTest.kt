package com.yanlisdefteri.app.e2e

import android.Manifest
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SampleEntry
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.system.grantOnDevice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class HomeE2eTest : AppE2eTest() {
    private fun due() =
        runBlocking {
            app.data.reviews
                .observeDue(app.today)
                .first()
        }

    private fun runningExam() = runBlocking { app.data.exams.observeActive().first() }

    @Test
    @Covers("ANA-01")
    fun qrButtonOpensTheScanner() {
        grantOnDevice(Manifest.permission.CAMERA)
        launchHome()

        tap("Karekod oku")

        waitDescription("Kapat")
        shown("Karekod oku")
        absent("Süreli deneme")
    }

    @Test
    @Covers("ANA-02")
    fun settingsButtonOpensSettings() {
        launchHome()

        tap("Ayarlar")

        shown("A4 düzeni")
        absent("Süreli deneme")
    }

    @Test
    @Covers("ANA-06")
    fun reviewRowOpensCardModeWithTodaysQuestions() {
        val due = due()
        val count = minOf(due.size, 10)
        assertTrue("Örnek veride bekleyen tekrar olmalı", count > 0)
        launchHome()
        shown(count.toString())

        click("Bugün tekrar edilecek")

        due.take(count).forEachIndexed { index, question ->
            shown("${index + 1} / $count")
            shown(topicName(checkNotNull(question.topicId)))
            click("Çözdüm")
        }
        val remaining = due.drop(count).map { it.id }.toSet()
        waitUntil { due().map { it.id }.toSet() == remaining }
    }

    @Test
    @Covers("ANA-06")
    fun reviewRowSaysThereIsNothingDueAndCannotBePressed() {
        // Bugün eklenen sorunun ilk tekrarı yarındır.
        runBlocking { app.reset(app.samples(Seed.SMALL).take(1)) }
        assertEquals(0, due().size)
        launchHome()

        shown("Bugün tekrar yok")

        compose.onNodeWithText("Bugün tekrar yok").assertHasNoClickAction()
    }

    private fun sameTopicToday(count: Int): List<SampleEntry> {
        val base = app.samples(Seed.SMALL).first()
        return List(count) { base.copy(id = 100 + it, askTeacher = false) }
    }

    @Test
    @Covers("ANA-07")
    fun repeatedMistakeRowOpensTheTopicsQuestions() {
        val other = app.samples(Seed.SMALL)[1]
        runBlocking { app.reset(sameTopicToday(3) + other) }
        launchHome()

        click("Üçgenler konusunda bu ay 3. yanlış")

        shown("3 soru gösteriliyor, toplam 4")
        absent(name(other))
    }

    @Test
    @Covers("AKIS-22")
    fun fiveMistakesInOneTopicThisMonthAreWarnedWithTheRightCount() {
        val lastMonth = sameTopicToday(1).single().copy(id = 200, addedOn = app.today.withDayOfMonth(1).minusDays(1))
        runBlocking { app.reset(sameTopicToday(5) + lastMonth) }

        launchHome()

        shown("Üçgenler konusunda bu ay 5. yanlış")
    }

    @Test
    @Covers("ANA-08")
    fun makePaperRowOpensPaperPreparation() {
        launchHome()

        click("A4 hazırla")

        shown("Önizle")
        bottomTab("A4").assertIsSelected()
        shown("A4 hazırla")
    }

    @Test
    @Covers("ANA-09")
    fun examRowOpensSetupAndResumesAHalfFinishedExam() {
        launchHome()
        click("Süreli deneme")
        click("Denemeyi başlat")
        shown("Bitir")
        val started = checkNotNull(runningExam())

        launch()
        click("Süreli deneme")

        shown("Bitir")
        absent("Denemeyi başlat")
        assertEquals(started.exam.id, runningExam()?.exam?.id)
    }

    @Test
    @Covers("ANA-11")
    fun retryReadsAgainAfterAReadError() {
        val settings = breakSettings()
        launch()
        shown("Defter açılamadı")

        check(settings.delete())
        click("Yeniden dene")

        shown("A4 hazırla")
        shown("Defterde 6 soru var")
    }

    // Bozuk ayar dosyası gerçek bir okuma hatasıdır.
    private fun breakSettings(): File {
        val context = ApplicationProvider.getApplicationContext<YanlisDefteriApplication>()
        val file = File(context.filesDir, "datastore/settings.preferences_pb")
        file.parentFile?.mkdirs()
        file.writeBytes(byteArrayOf(-1, -1, -1, -1))
        return file
    }
}
