@file:Suppress("InvalidPackageDeclaration", "ktlint:standard:package-name")

package com.yanlisdefteri.app.flow.correction

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.e2e.correction.Skip
import com.yanlisdefteri.app.e2e.correction.probeOnce
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.app.ui.edit.FakeEditGateway
import com.yanlisdefteri.app.ui.navigation.CropRoute
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val CROP = "Kırpma ve soruları ayırma"

private val TOOLBAR = listOf("Kapat", "Geri al", "1. çerçeve", "2. çerçeve", "Çerçeve ekle", "Çerçeveyi sil")
private val BEHIND_DELETE = TOOLBAR + "2 soruyu ayrı ayrı kes"
private val BEHIND_DISCARD = TOOLBAR + "3. çerçeve" + "4. çerçeve" + "4 soruyu ayrı ayrı kes"

/** Soruları ayır ekranının her durumunda listede olmayan, adsız, küçük ya da sessiz düğme kalmaz. */
@RunWith(AndroidJUnit4::class)
open class CropAuditTest {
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
            mapOf(Skip.OTHER_STATE to listOf("Kapat"), Skip.SELECTED to listOf("1. çerçeve")),
            listOf("2. çerçeve", "3. çerçeve", "Çerçeve ekle", "Çerçeveyi sil", "3 soruyu ayrı ayrı kes"),
        )
    }

    // İlk durumda seçili olan "1. çerçeve" burada basılır.
    @Test
    fun secondFrameSelectedKeepsTheFirstFrameLive() {
        val open = state { tapDescription("2. çerçeve") }
        val others = TOOLBAR - "Geri al" - "1. çerçeve" - "2. çerçeve" + "3. çerçeve" + "3 soruyu ayrı ayrı kes"

        compose.probeOnce(open, mapOf(Skip.OTHER_STATE to others, Skip.SELECTED to listOf("2. çerçeve")), listOf("1. çerçeve"))
    }

    @Test
    fun singleFrameHasOnlyListedLiveButtons() {
        val open =
            state {
                tap("Çerçeveyi sil")
                tap("Çerçeveyi sil")
            }

        audit("KIR-01", "KIR-02", "KIR-03", "KIR-04", "KIR-07")
        val skipped = mapOf(Skip.OTHER_STATE to listOf("Kapat", "Çerçeve ekle"), Skip.SELECTED to listOf("1. çerçeve"))
        compose.probeOnce(open, skipped, listOf("Geri al", "1 soruyu kes"))
    }

    @Test
    fun discardConfirmationHasOnlyListedLiveButtons() {
        val open =
            state {
                tap("Çerçeve ekle")
                tapDescription("Kapat")
            }

        audit("KIR-10", "KIR-11")
        compose.probeOnce(open, mapOf(Skip.BEHIND_DIALOG to BEHIND_DISCARD), listOf("Kaydetmeden çık", "Düzeltmeye devam et"))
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
        compose.probeOnce(open, mapOf(Skip.BEHIND_DIALOG to BEHIND_DELETE), listOf("Sil ve kes", "Vazgeç"))
    }

    @Test
    fun missingPhotoKeepsOnlyListedButtons() {
        host.edit = { FakeEditGateway().also { it.cropSource = null } }
        val open = state {}

        compose.onNodeWithText("Fotoğraf bulunamadı").assertExists()
        audit("KIR-01")
        compose.probeOnce(open, emptyMap(), listOf("Kapat"))
    }

    @Test
    fun loadFailureOffersALiveRetry() {
        host.failFirstLoad = true
        val open = state {}

        audit("KIR-01", "KIR-12")
        compose.probeOnce(open, mapOf(Skip.OTHER_STATE to listOf("Kapat")), listOf("Yeniden dene"))
    }
}
