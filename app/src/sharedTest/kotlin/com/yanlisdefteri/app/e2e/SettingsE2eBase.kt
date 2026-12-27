package com.yanlisdefteri.app.e2e

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import com.yanlisdefteri.app.AppContainer
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.integration.FakeAndroidKeyStore
import org.junit.Rule

private const val DARK_LUMINANCE = 0.5f

/** Ayarlar, karne, yedek ve widget testlerinin ortak adımları. */
@Suppress("TooManyFunctions")
abstract class SettingsE2eBase : AppE2eTest() {
    @get:Rule(order = -1)
    val keyStore = FakeAndroidKeyStore()

    protected val application: YanlisDefteriApplication get() = ApplicationProvider.getApplicationContext()

    /** Kapsayıcının tembel bir bağımlılığını açılıştan önce değiştirir. */
    protected fun <T : Any> override(
        property: String,
        value: T,
    ) {
        val field = AppContainer::class.java.getDeclaredField("$property\$delegate")
        field.isAccessible = true
        field.set(app.container, lazyOf(value))
    }

    protected fun await(matcher: SemanticsMatcher) = waitUntil { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    /** Ayarlar okunana kadar düğme pasiftir; pasifken basmak sessizce boşa gider. */
    private fun press(matcher: SemanticsMatcher) {
        await(matcher and isEnabled())
        val node = compose.onAllNodes(matcher)[0]
        val scrollable = compose.onAllNodes(matcher and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes()
        if (scrollable.isNotEmpty()) node.performScrollTo()
        node.performClick()
        compose.waitForIdle()
    }

    protected fun pressText(text: String) = press(hasText(text))

    protected fun pressDescription(part: String) = press(hasContentDescription(part, substring = true))

    protected fun launchApp() {
        launch()
        await(hasContentDescription("Ayarlar"))
    }

    protected fun openSettings() {
        pressDescription("Ayarlar")
        waitText("Yapay zekâ bağlantısı")
        // Alt yazılar gelmeden ekran yüklenmiş sayılmaz.
        await(hasText("Henüz yedek alınmadı") or hasText("Son yedek", substring = true))
    }

    protected fun launchSettings() {
        launchApp()
        openSettings()
    }

    // Sol kenar her zaman ekran zeminidir.
    protected fun dark(): Boolean {
        compose.waitForIdle()
        val pixels = compose.onRoot().captureToImage().toPixelMap()
        return pixels[2, pixels.height / 2].luminance() < DARK_LUMINANCE
    }

    protected fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))

    protected fun type(
        label: String,
        value: String,
    ) {
        // Alan, bağlantı bilgileri okunana kadar yazı kabul etmez.
        await(hasSetTextAction() and hasText(label))
        field(label).performScrollTo().performClick()
        field(label).performTextReplacement(value)
        // Açık klavye sonraki düğmeyi örtmesin.
        Espresso.closeSoftKeyboard()
        compose.waitForIdle()
    }
}
