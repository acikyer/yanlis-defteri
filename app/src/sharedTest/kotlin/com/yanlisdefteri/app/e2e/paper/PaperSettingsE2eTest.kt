package com.yanlisdefteri.app.e2e.paper

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val TITLE = "Deneme başlığı"
private const val NAME_LINE = "Ad soyad:"
private const val GAP = "Sorular arası boşluk"
private const val MARGIN = "Kenar boşluğu"

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class PaperSettingsE2eTest : PaperE2eTest() {
    private fun relaunchIntoSettings() {
        reopenPaper(app.entries.size)
        openSettings()
    }

    /** Kutuyu çevirir, kaydeder, yeniden açınca durduğunu görür ve PDF döner. */
    private fun toggleAndPrint(
        label: String,
        on: Boolean,
    ): PrintedPdf {
        openSettings()
        scrollClick(label)
        saveSettings()
        relaunchIntoSettings()
        val box = compose.onNodeWithText(label)
        if (on) box.assertIsOn() else box.assertIsOff()
        tap("Geri")
        waitText("Önizle")
        return printed()
    }

    private fun checkOption(
        label: String,
        initiallyOn: Boolean,
        printedIn: (PrintedPdf) -> Boolean,
    ) {
        openPaper()
        assertEquals(initiallyOn, printedIn(printed()))

        assertEquals(!initiallyOn, printedIn(toggleAndPrint(label, !initiallyOn)))
        assertEquals(initiallyOn, printedIn(toggleAndPrint(label, initiallyOn)))
    }

    private fun defaultOn(label: String): Boolean {
        openPaper()
        openSettings()
        val config = compose.onNodeWithText(label).fetchSemanticsNode().config
        tap("Geri")
        waitText("Önizle")
        return config.toString().contains("ToggleableState : On")
    }

    @Test
    @Covers("AYK-01")
    fun backLeavesWithoutSaving() {
        openPaper()
        openSettings()
        typeTitle(TITLE)

        tap("Geri")

        waitText("Önizle")
        assertTrue(TITLE !in printed().texts)
        openSettings()
        assertTrue(!exists(androidx.compose.ui.test.hasText(TITLE)))
    }

    @Test
    @Covers("AYK-02", "AYK-10")
    fun savedTitleShowsOnTheSampleAndThePrintAndSurvivesRelaunch() {
        openPaper()
        openSettings()
        typeTitle(TITLE)
        // Biri başlık alanı, biri kâğıt örneği.
        waitUntil { compose.onAllNodes(androidx.compose.ui.test.hasText(TITLE)).fetchSemanticsNodes().size == 2 }

        saveSettings()

        shown("A4 hazırla")
        assertTrue(printed().pages.all { TITLE in it.texts })
        relaunchIntoSettings()
        compose.onNode(hasSetTextAction()).assertTextContains(TITLE)
        tap("Geri")
        assertTrue(TITLE in printed().texts)
    }

    @Test
    @Covers("AYK-04")
    fun dateToggleIsPrintedAndKept() {
        checkOption("Tarih", defaultOn("Tarih")) { printedDate in it.texts }
    }

    @Test
    @Covers("AYK-05")
    fun nameFieldToggleIsPrintedAndKept() {
        checkOption("Ad soyad alanı", defaultOn("Ad soyad alanı")) { pdf -> pdf.texts.any { it.startsWith(NAME_LINE) } }
    }

    @Test
    @Covers("AYK-06")
    fun pageNumberToggleIsPrintedAndKept() {
        checkOption("Sayfa numarası", defaultOn("Sayfa numarası")) { pdf ->
            pdf.texts.any { Regex("\\d+ / \\d+").matches(it) }
        }
    }

    @Test
    @Covers("AYK-07")
    fun sourceToggleIsPrintedAndKept() {
        checkOption("Soru altında kitap ve test", defaultOn("Soru altında kitap ve test")) { pdf ->
            pdf.texts.any { "Test " in it }
        }
    }

    @Test
    @Covers("AYK-08", "AYK-09")
    fun steppersStopAtTheBoundsAndChangeThePrint() {
        openPaper()
        openSettings()
        step(MARGIN, "Azalt", 30)
        stepper(MARGIN, "Azalt").assertIsNotEnabled()
        stepper(MARGIN, "Artır").assertIsEnabled()
        step(GAP, "Azalt", 30)
        stepper(GAP, "Azalt").assertIsNotEnabled()
        saveSettings()
        val tight = printed()

        openSettings()
        step(MARGIN, "Artır", 30)
        stepper(MARGIN, "Artır").assertIsNotEnabled()
        stepper(MARGIN, "Azalt").assertIsEnabled()
        step(GAP, "Artır", 40)
        stepper(GAP, "Artır").assertIsNotEnabled()
        saveSettings()
        val wide = printed()

        assertTrue(wide.images.minOf { it.left } > tight.images.minOf { it.left })
        relaunchIntoSettings()
        stepper(MARGIN, "Artır").assertIsNotEnabled()
        stepper(GAP, "Artır").assertIsNotEnabled()
    }
}
