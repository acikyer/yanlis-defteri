package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.assertIsNotSelected
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BottomNavE2eTest : AppE2eTest() {
    @Test
    @Covers("GEZ-01", "GEZ-02")
    fun homeAndNotebookTabsOpenTheirScreens() {
        launchHome()

        tab("Defter")
        shown("6 soru")
        bottomTab("Ana ekran").assertIsNotSelected()

        tab("Ana ekran")
        shown("Süreli deneme")
        bottomTab("Defter").assertIsNotSelected()
    }

    @Test
    @Covers("GEZ-04", "GEZ-05")
    fun topicsAndPaperTabsOpenTheirScreens() {
        launchHome()

        tab("Konular")
        shown("3 ve üstü")

        tab("A4")
        shown("A4 hazırla")
        shown("Önizle")
    }
}
