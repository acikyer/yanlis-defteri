@file:Suppress("InvalidPackageDeclaration", "ktlint:standard:package-name")

package com.yanlisdefteri.app.flow.correction

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.e2e.correction.probeOnce
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.app.ui.edit.FakeEditGateway
import com.yanlisdefteri.app.ui.navigation.EditRoute
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val EDIT = "Düzeltme"
private const val RESULTS = "Sonuçlar"

private val TOOLS = listOf("Döndür", "Gölge", "Netlik", "Kalem izi")

// Her durumda bulunan düğmeler; açılış durumunda (seçili "Gölge" dışında) bir kez basılır.
private val SHARED = listOf("Geri", "Orijinale dön", "Önce ve sonra", "Kırp") + TOOLS + "Tamam"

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

    private fun probe(
        open: () -> Unit,
        skipped: List<String>,
        pressed: List<String>,
    ) = compose.probeOnce(open, skipped, pressed)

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
        probe(
            open,
            listOf("Gölge"),
            listOf("Geri", "Orijinale dön", "Önce ve sonra", "Kırp", "Döndür", "Netlik", "Kalem izi", "Gölge ayarı", "Tamam"),
        )
    }

    // Açılışta seçili olan "Gölge" burada basılır.
    @Test
    fun rotationSettingHasOnlyListedLiveButtons() {
        val open = state { scrollTap("Döndür") }

        audit(always + listOf("DUZ-09", "DUZ-11"))
        probe(open, SHARED - "Gölge", listOf("Gölge", "90° döndür", "Döndür ayarı"))
    }

    @Test
    fun sharpnessSettingHasOnlyListedLiveButtons() {
        val open = state { scrollTap("Netlik") }

        audit(always + "DUZ-09")
        probe(open, SHARED, listOf("Netlik ayarı"))
    }

    @Test
    fun penSettingHasOnlyListedLiveButtons() {
        val open = state { scrollTap("Kalem izi") }

        audit(always + "DUZ-15")
        probe(open, SHARED, listOf("Renkli kalemi sil"))
    }

    @Test
    fun originalViewHasOnlyListedLiveButtons() {
        val open = state { tapDescription("Orijinale dön") }

        audit(listOf("DUZ-01", "DUZ-10", "DUZ-12"))
        probe(open, SHARED - "Orijinale dön" + "Gölge ayarı", listOf("Otomatik düzeltmeyi geri getir"))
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
        probe(open, SHARED + "90° döndür" + "Döndür ayarı", listOf("Kaydetmeden çık", "Düzeltmeye devam et"))
    }

    @Test
    fun missingQuestionKeepsOnlyListedButtons() {
        host.edit = { FakeEditGateway().also { it.source = null } }
        // Tek düğmesi olan "Geri" açılış durumunda basılır.
        state {}

        compose.onNodeWithText("Soru bulunamadı").assertExists()
        audit(listOf("DUZ-01"))
    }

    @Test
    fun loadFailureOffersALiveRetry() {
        host.failFirstLoad = true
        val open = state {}

        // Listede bu bölümün "Yeniden dene" satırı yoktur; Sonuçlar'daki aynı adlı satır kullanılır.
        ScreenAuditor(compose, listOf(EDIT, RESULTS), listOf("DUZ-01", "SON-10"), tools + ("konu" to setOf("-"))).audit()
        probe(open, listOf("Geri"), listOf("Yeniden dene"))
    }

    @Test
    fun previewFailureOffersALiveRetry() {
        host.failFirstPreview = true
        val open = state {}

        ScreenAuditor(compose, listOf(EDIT, RESULTS), listOf("DUZ-10", "SON-10"), tools + ("konu" to setOf("-"))).audit()
        probe(open, SHARED - "Önce ve sonra" + "Gölge ayarı", listOf("Yeniden dene"))
    }
}
