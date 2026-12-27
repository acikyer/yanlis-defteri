@file:Suppress("InvalidPackageDeclaration", "ktlint:standard:package-name")

package com.yanlisdefteri.app.flow.correction

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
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
private const val BEHIND = "Onay penceresinin arkasında kalır, dokunulamaz"
private const val DUPLICATE = "Aynı soru uyarısı"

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

    private fun probe(open: () -> Unit) {
        DeadButtonProbe(compose, open, values = topics).probe()
    }

    @Test
    fun loadedResultsHaveOnlyListedLiveButtons() {
        host.show(ResultsRoute)

        audit("SON-01", "SON-02", "SON-03", "SON-04", "SON-05", "SON-06", "SON-07", "SON-10", "SON-11")
        probe(host::reset)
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
        DeadButtonProbe(compose, open, mapOf("3 soruyu deftere kaydet" to BEHIND), topics).probe()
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
        DeadButtonProbe(compose, open, mapOf("Fotoğrafı sil" to BEHIND), topics).probe()
    }

    @Test
    fun emptyResultsHaveOnlyTheBackButton() {
        host.results = { FakeResultsGateway(ResultsSnapshot()) }
        host.show(ResultsRoute)

        compose.onNodeWithText("Sonuç yok").assertExists()
        audit("SON-01")
        probe(host::reset)
    }

    @Test
    @Covers("SON-10")
    fun unreadableResultsAreReadAgainOnRetry() {
        host.failFirstResults = true
        host.show(ResultsRoute)
        audit("SON-01", "SON-10")
        probe(host::reset)
        host.reset()

        host.tap("Yeniden dene")

        compose.onNodeWithContentDescription("Soru 1, Üçgenler").assertExists()
    }

    @Test
    fun duplicateScreenHasOnlyListedLiveButtons() {
        host.show(DuplicateRoute("3"))
        compose.mainClock.advanceTimeBy(1_000)

        ScreenAuditor(compose, listOf(DUPLICATE), listOf("AYN-01", "AYN-02", "AYN-03")).audit()
        DeadButtonProbe(compose, host::reset).probe()
    }

    @Test
    fun unreadableDuplicateOffersALiveRetry() {
        host.failFirstResults = true
        host.show(DuplicateRoute("3"))

        // Listede bu bölümün "Yeniden dene" satırı yoktur; Sonuçlar'daki aynı adlı satır kullanılır.
        ScreenAuditor(compose, listOf(DUPLICATE, RESULTS), listOf("AYN-01", "SON-10"), topics, setOf("SON-03")).audit()
        DeadButtonProbe(compose, host::reset).probe()
    }
}
