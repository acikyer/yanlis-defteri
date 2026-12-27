@file:Suppress("InvalidPackageDeclaration", "ktlint:standard:package-name")

package com.yanlisdefteri.app.flow.correction

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.e2e.correction.probeOnce
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.app.ui.edit.FakeEditGateway
import com.yanlisdefteri.app.ui.navigation.CropRoute
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val CROP = "Kırpma ve soruları ayırma"
private const val EDIT = "Düzeltme"
private const val RESULTS = "Sonuçlar"

private val TOOLBAR = listOf("Kapat", "Geri al", "1. çerçeve", "2. çerçeve", "Çerçeve ekle", "Çerçeveyi sil")
private val BEHIND_DELETE = TOOLBAR + "2 soruyu ayrı ayrı kes"
private val BEHIND_DISCARD = TOOLBAR + "3. çerçeve" + "4. çerçeve" + "4 soruyu ayrı ayrı kes"

/** Soruları ayır ekranının her durumunda listede olmayan, adsız, küçük ya da sessiz düğme kalmaz. */
@RunWith(AndroidJUnit4::class)
class CropAuditTest {
    @get:Rule
    val compose = createComposeRule()

    private val host by lazy { CorrectionHost(compose) }

    private fun state(steps: CorrectionHost.() -> Unit): () -> Unit {
        host.show(CropRoute("7"))
        val open = {
            host.reset()
            host.steps()
        }
        open()
        return open
    }

    private fun audit(vararg expected: String) {
        ScreenAuditor(compose, listOf(CROP), expected.toList()).audit()
    }

    @Test
    fun framesHaveOnlyListedLiveButtons() {
        val open = state {}

        audit("KIR-01", "KIR-03", "KIR-04", "KIR-05", "KIR-06")
        compose.probeOnce(
            open,
            listOf("Kapat", "1. çerçeve"),
            listOf("2. çerçeve", "3. çerçeve", "Çerçeve ekle", "Çerçeveyi sil", "3 soruyu ayrı ayrı kes"),
        )
    }

    @Test
    fun singleFrameHasOnlyListedLiveButtons() {
        val open =
            state {
                tap("Çerçeveyi sil")
                tap("Çerçeveyi sil")
            }

        audit("KIR-01", "KIR-02", "KIR-03", "KIR-04", "KIR-07")
        compose.probeOnce(open, listOf("Kapat", "1. çerçeve", "Çerçeve ekle"), listOf("Geri al", "1 soruyu kes"))
    }

    // Kaydetmeden çıkma onayının düğmeleri listede yalnız [EDIT] bölümündedir.
    @Test
    fun discardConfirmationHasOnlyListedLiveButtons() {
        val open =
            state {
                tap("Çerçeve ekle")
                tapDescription("Kapat")
            }

        ScreenAuditor(compose, listOf(CROP, EDIT), listOf("DUZ-13", "DUZ-14"), mapOf("araç" to setOf("-"))).audit()
        compose.probeOnce(open, BEHIND_DISCARD, listOf("Kaydetmeden çık", "Düzeltmeye devam et"))
    }

    @Test
    fun deleteConfirmationHasOnlyListedLiveButtons() {
        val open =
            state {
                tap("Çerçeveyi sil")
                tap("2 soruyu ayrı ayrı kes")
            }

        compose.onNodeWithText("1 soru silinecek").assertExists()
        audit("KIR-08", "KIR-09")
        compose.probeOnce(open, BEHIND_DELETE, listOf("Sil ve kes", "Vazgeç"))
    }

    @Test
    fun missingPhotoKeepsOnlyListedButtons() {
        host.edit = { FakeEditGateway().also { it.cropSource = null } }
        val open = state {}

        compose.onNodeWithText("Fotoğraf bulunamadı").assertExists()
        audit("KIR-01")
        compose.probeOnce(open, emptyList(), listOf("Kapat"))
    }

    @Test
    fun loadFailureOffersALiveRetry() {
        host.failFirstLoad = true
        val open = state {}

        // Listede bu bölümün "Yeniden dene" satırı yoktur; Sonuçlar'daki aynı adlı satır kullanılır.
        ScreenAuditor(compose, listOf(CROP, RESULTS), listOf("KIR-01", "SON-10"), mapOf("konu" to setOf("-"))).audit()
        compose.probeOnce(open, listOf("Kapat"), listOf("Yeniden dene"))
    }
}
