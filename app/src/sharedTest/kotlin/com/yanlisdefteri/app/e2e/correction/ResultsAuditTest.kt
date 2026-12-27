@file:Suppress("InvalidPackageDeclaration", "ktlint:standard:package-name")

package com.yanlisdefteri.app.flow.correction

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.e2e.correction.probeOnce
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.app.ui.navigation.DuplicateRoute
import com.yanlisdefteri.app.ui.navigation.ResultsRoute
import com.yanlisdefteri.app.ui.results.FakeResultsGateway
import com.yanlisdefteri.app.ui.results.ResultsSnapshot
import com.yanlisdefteri.app.ui.results.draft
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val RESULTS = "Sonuçlar"
private const val DUPLICATE = "Aynı soru uyarısı"

private val ROWS =
    listOf(
        "Soru 1, Üçgenler",
        "Soru 2, Konu yok",
        "Soru 3, Üçgenler",
        "1 soru defterde zaten var, Üçgenler, 12 Aralık’ta eklenmiş",
    )

// İlk hatalı fotoğraf yeniden çekim, ikincisi işlem hatasıdır.
private val FIRST_FAILED =
    listOf(
        "Yeniden çek",
        "Yine de kaydet",
        "Soruları elle ayır",
        "Fotoğrafı sil",
    )

private val SECOND_FAILED =
    listOf(
        "Yeniden çek",
        "Yeniden dene",
        "Soruları elle ayır",
        "Fotoğrafı sil",
    )

private val LOADED = ROWS + FIRST_FAILED + SECOND_FAILED + "3 soruyu deftere kaydet"
private val BEHIND_SAVE = LOADED + "Geri"
private val BEHIND_DELETE = ROWS + FIRST_FAILED + "3 soruyu deftere kaydet" + "Geri"

/** Sonuçlar ve aynı soru ekranlarında listede olmayan, adsız, küçük ya da sessiz düğme kalmaz. */
@RunWith(AndroidJUnit4::class)
class ResultsAuditTest {
    @get:Rule
    val compose = createComposeRule()

    private val host by lazy { CorrectionHost(compose) }
    private val topics = mapOf("konu" to setOf("Üçgenler", "Konu yok"))

    private fun audit(vararg expected: String) {
        ScreenAuditor(compose, listOf(RESULTS), expected.toList(), topics, fragmentCodes = setOf("SON-03")).audit()
    }

    @Test
    fun loadedResultsHaveOnlyListedLiveButtons() {
        host.show(ResultsRoute)

        audit("SON-01", "SON-02", "SON-03", "SON-04", "SON-05", "SON-06", "SON-07", "SON-10", "SON-11")
        compose.probeOnce(host::reset, listOf("Geri"), LOADED)
    }

    @Test
    fun saveConfirmationHasOnlyListedLiveButtons() {
        host.show(ResultsRoute)
        val open = {
            host.reset()
            host.tap("3 soruyu deftere kaydet")
        }
        open()

        audit("SON-08", "SON-09")
        compose.probeOnce(open, BEHIND_SAVE, listOf("Yine de ekle", "Vazgeç"))
    }

    @Test
    fun deleteConfirmationHasOnlyListedLiveButtons() {
        host.results = {
            sampleResults().also { it.snapshot.value = it.snapshot.value.copy(failed = it.snapshot.value.failed.take(1)) }
        }
        host.show(ResultsRoute)
        val open = {
            host.reset()
            host.scrollTap("Fotoğrafı sil")
        }
        open()

        audit("SON-09", "SON-12")
        compose.probeOnce(open, BEHIND_DELETE, listOf("Sil", "Vazgeç"))
    }

    @Test
    fun emptyResultsHaveOnlyTheBackButton() {
        host.results = { FakeResultsGateway(ResultsSnapshot()) }
        host.show(ResultsRoute)

        compose.onNodeWithText("Sonuç yok").assertExists()
        audit("SON-01")
        compose.probeOnce(host::reset, emptyList(), listOf("Geri"))
    }

    @Test
    @Covers("SON-10")
    fun unreadableResultsAreReadAgainOnRetry() {
        host.failFirstResults = true
        host.show(ResultsRoute)
        audit("SON-01", "SON-10")
        compose.probeOnce(host::reset, listOf("Geri"), listOf("Yeniden dene"))
        host.reset()

        host.tap("Yeniden dene")

        compose.onNodeWithContentDescription("Soru 1, Üçgenler").assertExists()
    }

    @Test
    fun duplicateScreenHasOnlyListedLiveButtons() {
        host.show(DuplicateRoute("3"))
        compose.mainClock.advanceTimeBy(1_000)

        ScreenAuditor(compose, listOf(DUPLICATE), listOf("AYN-01", "AYN-02", "AYN-03")).audit()
        compose.probeOnce(host::reset, emptyList(), listOf("Geri", "Yenisini ekleme", "Farklı soru, ikisi de kalsın"))
    }

    @Test
    fun unreadableDuplicateOffersALiveRetry() {
        host.failFirstResults = true
        host.show(DuplicateRoute("3"))

        // Listede bu bölümün "Yeniden dene" satırı yoktur; Sonuçlar'daki aynı adlı satır kullanılır.
        ScreenAuditor(compose, listOf(DUPLICATE, RESULTS), listOf("AYN-01", "SON-10"), topics, setOf("SON-03")).audit()
        compose.probeOnce(host::reset, listOf("Geri"), listOf("Yeniden dene"))
    }
}
