@file:Suppress("InvalidPackageDeclaration", "ktlint:standard:package-name")

package com.yanlisdefteri.app.flow.correction

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.app.ui.edit.FakeEditGateway
import com.yanlisdefteri.app.ui.navigation.EditRoute
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val EDIT = "Düzeltme"
private const val RESULTS = "Sonuçlar"
private const val BEHIND = "Onay penceresinin arkasında kalır, dokunulamaz"

/** Düzeltme ekranının her durumunda listede olmayan, adsız, küçük ya da sessiz düğme kalmaz. */
@Suppress("TooManyFunctions") // Her ekran durumu ayrı bir test.
@RunWith(AndroidJUnit4::class)
class EditAuditTest {
    @get:Rule
    val compose = createComposeRule()

    private val host by lazy { CorrectionHost(compose) }
    private val tools = mapOf("araç" to setOf("Döndür", "Gölge", "Netlik", "Kalem izi"))
    private val always = listOf("DUZ-01", "DUZ-02", "DUZ-04", "DUZ-05", "DUZ-06", "DUZ-07", "DUZ-08", "DUZ-10")

    private fun audit(expected: List<String>) {
        ScreenAuditor(compose, listOf(EDIT), expected, tools).audit()
    }

    /** Seçili aracın düğmesine yeniden basmak bir şey değiştirmez. */
    private fun probe(
        selected: String?,
        open: () -> Unit,
    ) {
        val allowed = selected?.let { mapOf(it to "Seçili aracın ayarı zaten açık") }.orEmpty()
        DeadButtonProbe(compose, open, allowed).probe()
    }

    private fun state(steps: CorrectionHost.() -> Unit): () -> Unit {
        host.show(EditRoute("2"))
        val open = {
            host.reset()
            host.steps()
        }
        open()
        return open
    }

    @Test
    fun shadowSettingHasOnlyListedLiveButtons() {
        val open = state {}

        audit(always + listOf("DUZ-03", "DUZ-09"))
        probe("Gölge", open)
    }

    @Test
    fun rotationSettingHasOnlyListedLiveButtons() {
        val open = state { scrollTap("Döndür") }

        audit(always + listOf("DUZ-09", "DUZ-11"))
        probe(null, open)
    }

    @Test
    fun sharpnessSettingHasOnlyListedLiveButtons() {
        val open = state { scrollTap("Netlik") }

        audit(always + "DUZ-09")
        probe("Netlik", open)
    }

    @Test
    fun penSettingHasOnlyListedLiveButtons() {
        val open = state { scrollTap("Kalem izi") }

        audit(always + "DUZ-15")
        probe("Kalem izi", open)
    }

    @Test
    fun originalViewHasOnlyListedLiveButtons() {
        val open = state { tapDescription("Orijinale dön") }

        audit(listOf("DUZ-01", "DUZ-10", "DUZ-12"))
        probe("Gölge", open)
    }

    @Test
    fun discardConfirmationHasOnlyListedLiveButtons() {
        val open =
            state {
                scrollTap("Netlik")
                scrollTap("Döndür")
                tapDescription("Geri")
            }

        compose.onNodeWithText("Değişiklikler kaydedilmedi").assertExists()
        audit(listOf("DUZ-13", "DUZ-14"))
        DeadButtonProbe(compose, open, listOf("Geri", "Döndür", "90° döndür").associateWith { BEHIND }).probe()
    }

    @Test
    fun missingQuestionKeepsOnlyListedButtons() {
        host.edit = { FakeEditGateway().also { it.source = null } }
        val open = state {}

        compose.onNodeWithText("Soru bulunamadı").assertExists()
        audit(listOf("DUZ-01"))
        probe(null, open)
    }

    @Test
    fun loadFailureOffersALiveRetry() {
        host.failFirstLoad = true
        val open = state {}

        // Listede bu bölümün "Yeniden dene" satırı yoktur; Sonuçlar'daki aynı adlı satır kullanılır.
        ScreenAuditor(compose, listOf(EDIT, RESULTS), listOf("DUZ-01", "SON-10"), tools + ("konu" to setOf("-"))).audit()
        probe(null, open)
    }

    @Test
    fun previewFailureOffersALiveRetry() {
        host.failFirstPreview = true
        val open = state {}

        ScreenAuditor(compose, listOf(EDIT, RESULTS), listOf("DUZ-10", "SON-10"), tools + ("konu" to setOf("-"))).audit()
        probe("Gölge", open)
    }
}
