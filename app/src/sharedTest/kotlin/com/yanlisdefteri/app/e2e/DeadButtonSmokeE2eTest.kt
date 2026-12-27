package com.yanlisdefteri.app.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

/** Telefonda koşan küçük ölü düğme yoklaması; tamamı `app/src/test` içindeki DeadButtonE2eTest'tedir. */
@RunWith(AndroidJUnit4::class)
class DeadButtonSmokeE2eTest : AppE2eTest() {
    @Test
    fun selectionSheet() {
        val open = {
            launchNotebook()
            tap("Süz")
            click("Konu")
            waitText("Tamam")
        }
        // Yoklayıcı pencerenin arkasındaki süzme düğmelerine de basar; onları süzme yoklaması denetler.
        val behind = listOf("Temizle", "Konu, Hepsi", "Hepsi").associateWith { "Açık alt sayfanın arkasında" }

        probe(behind, open)
    }
}
