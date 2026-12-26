package com.yanlisdefteri.app.ui.paper

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.paper.PaperSettings
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.FakeSettingsStore
import com.yanlisdefteri.app.testing.Landscape
import com.yanlisdefteri.app.testing.LargeFont
import com.yanlisdefteri.app.testing.PaperFixture
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.syntheticImage
import com.yanlisdefteri.core.sheet.SheetLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@Suppress("TooManyFunctions") // Her test bir düğme ya da durumdur.
@RunWith(AndroidJUnit4::class)
class PaperSettingsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var backCount = 0
    private var pickerLaunches = 0
    private val picked = Uri.parse("content://test/logo")

    private val registry =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry =
                object : ActivityResultRegistry() {
                    override fun <I, O> onLaunch(
                        requestCode: Int,
                        contract: ActivityResultContract<I, O>,
                        input: I,
                        options: ActivityOptionsCompat?,
                    ) {
                        pickerLaunches++
                        dispatchResult(requestCode, android.app.Activity.RESULT_OK, android.content.Intent().setData(picked))
                    }
                }
        }

    private fun show(
        fixture: PaperFixture,
        name: String = "settings",
        wrapper: @Composable (@Composable () -> Unit) -> Unit = { it() },
    ) {
        compose.captureScreen(name) {
            wrapper {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides registry) {
                    PaperSettingsDestination(fixture.dependencies, onBack = { backCount++ })
                }
            }
        }
    }

    private fun stepperButton(
        group: String,
        label: String,
    ) = compose.onNode(hasContentDescription(label) and hasAnyAncestor(hasContentDescription(group)))

    @Test
    @Covers("AYK-02")
    fun automaticTitleIsShownAndTypedTitleAppearsInTheExample() {
        val fixture = PaperFixture()
        show(fixture)
        compose.onNode(isHeading() and hasText("Kâğıt ayarları")).assertIsDisplayed()
        // Örnek kâğıtta ve alanın yer tutucusunda.
        compose.onAllNodes(hasText("Matematik yanlışları")).assertCountEquals(2)
        compose.onNodeWithText("25.12.2026").assertIsDisplayed()

        compose.onNode(hasSetTextAction()).performTextInput("Hafta sonu")

        compose.onAllNodes(hasText("Hafta sonu")).assertCountEquals(2)
    }

    @Test
    @Covers("AYK-12")
    fun unreadableSettingsOfferRetry() {
        val fixture = PaperFixture()
        val store = BrokenSettingsStore(fixture.store)
        compose.captureScreen("settings-failed-large-font") {
            LargeFont { PaperSettingsDestination(fixture.dependencies.copy(settingsStore = store), onBack = {}) }
        }
        compose.onNodeWithText("Ayarlar okunamadı.").assertIsDisplayed()
        compose.onNodeWithText("Kaydet").assertIsNotEnabled()

        store.failing = false
        compose.onNodeWithText("Yeniden dene").performClick()

        compose.onNodeWithText("Ayarlar okunamadı.").assertDoesNotExist()
        compose.onNodeWithText("Kaydet").assertIsEnabled()
    }

    @Test
    @Covers("AYK-11")
    fun removingTheLogoIsSaved() {
        val fixture = PaperFixture(store = FakeSettingsStore(PaperSettings(logo = syntheticImage("L"))))
        show(fixture)

        compose.onNodeWithText("Kaldır").performScrollTo().performClick()
        compose.onNodeWithText("Kaldır").assertDoesNotExist()
        compose.onNodeWithText("Kaydet").performClick()

        assertNull(fixture.store.settings.value.logo)
    }

    @Test
    @Covers("AYK-10")
    fun saveKeepsTemplateAndQrAndGoesBack() {
        val fixture = PaperFixture()
        show(fixture)
        compose.onNode(hasSetTextAction()).performTextInput("  Tekrar  ")
        // A4 ekranında bu sırada değişen alanlar eski kopyayla ezilmemeli.
        fixture.store.settings.value = PaperSettings(layout = SheetLayout.CUTOUT, showQrCode = false)

        compose.onNodeWithText("Kaydet").performClick()
        compose.waitForIdle()

        val saved = fixture.store.settings.value
        assertEquals(PaperSettings(layout = SheetLayout.CUTOUT, showQrCode = false, customTitle = "Tekrar"), saved)
        assertEquals(1, backCount)
    }

    @Test
    fun emptiedTitleIsSavedAsAutomatic() {
        val fixture = PaperFixture(store = FakeSettingsStore(PaperSettings(customTitle = "Eski")))
        show(fixture)
        compose.onNode(hasSetTextAction()).performTextClearance()

        compose.onNodeWithText("Kaydet").performClick()

        assertNull(fixture.store.settings.value.customTitle)
    }

    @Test
    @Covers("AYK-01")
    fun backDiscardsEdits() {
        val fixture = PaperFixture()
        show(fixture)
        compose.onNodeWithText("Tarih").performClick()

        compose.onNodeWithContentDescription("Geri").performClick()

        assertEquals(PaperSettings(), fixture.store.settings.value)
        assertEquals(0, fixture.store.saveCount)
        assertEquals(1, backCount)
    }

    @Test
    @Covers("AYK-04", "AYK-05", "AYK-06", "AYK-07")
    fun everyCheckboxTogglesAndIsSaved() {
        val fixture = PaperFixture()
        show(fixture)
        listOf("Tarih", "Ad soyad alanı", "Sayfa numarası", "Soru altında kitap ve test").forEach {
            compose.onNodeWithText(it).performScrollTo().assertIsOn().performClick()
            compose.onNodeWithText(it).assertIsOff()
        }

        compose.onNodeWithText("Kaydet").performClick()

        assertEquals(
            PaperSettings(showDate = false, showName = false, showPageNumber = false, showSource = false),
            fixture.store.settings.value,
        )
        compose.onNodeWithText("25.12.2026").assertDoesNotExist()
        compose.onNodeWithText("Ad soyad: ________").assertDoesNotExist()
    }

    @Test
    @Covers("AYK-08", "AYK-09")
    fun steppersChangeTheirOwnValueAndStopAtTheRange() {
        val fixture = PaperFixture()
        show(fixture)
        stepperButton("Sorular arası boşluk", "Artır").performScrollTo().performClick()
        stepperButton("Kenar boşluğu", "Azalt").performScrollTo().performClick()
        compose.onNodeWithText("9 mm").assertIsDisplayed()
        compose.onNodeWithText("11 mm").assertIsDisplayed()

        repeat(20) { stepperButton("Sorular arası boşluk", "Azalt").performClick() }
        repeat(20) { stepperButton("Kenar boşluğu", "Artır").performClick() }

        stepperButton("Sorular arası boşluk", "Azalt").assertIsNotEnabled()
        stepperButton("Kenar boşluğu", "Artır").assertIsNotEnabled()
        compose.onNodeWithText("Kaydet").performClick()
        assertEquals(8, fixture.store.settings.value.gapMm)
        assertEquals(30, fixture.store.settings.value.marginMm)
    }

    @Test
    @Covers("AYK-03")
    fun logoIsPickedShownRemovedAndSaved() {
        val logo = syntheticImage("L", 100, 100)
        val fixture = PaperFixture()
        fixture.store.nextLogo = logo
        show(fixture)
        compose.onNodeWithText("Kaldır").assertDoesNotExist()

        compose.onNodeWithText("Değiştir").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription("Logo")).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, pickerLaunches)
        assertEquals(listOf(picked), fixture.store.imported)

        compose.onNodeWithText("Kaldır").performScrollTo().performClick()
        compose.onNodeWithText("Kaldır").assertDoesNotExist()
        compose.onNodeWithText("Değiştir").performClick()
        compose.onNodeWithText("Kaydet").performClick()
        assertEquals(logo, fixture.store.settings.value.logo)
    }

    @Test
    fun unreadableImageIsReported() {
        show(PaperFixture())

        compose.onNodeWithText("Değiştir").performScrollTo().performClick()

        compose.onNodeWithText("Görsel açılamadı.").assertIsDisplayed()
        compose.onNodeWithText("Değiştir").assertIsEnabled()
    }

    @Test
    fun failedSaveStaysOnScreen() {
        val fixture = PaperFixture()
        fixture.store.failing = true
        show(fixture)

        compose.onNodeWithText("Kaydet").performClick()

        compose.onNodeWithText("Değişiklik kaydedilemedi.").assertIsDisplayed()
        assertEquals(0, backCount)
    }

    @Test
    fun largeFontScrollsToTheSteppers() {
        show(PaperFixture(), "settings-large-font") { LargeFont(it) }

        stepperButton("Kenar boşluğu", "Artır").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Kaydet").assertIsDisplayed()
    }

    @Test
    fun landscapeScrollsToTheSteppers() {
        show(PaperFixture(), "settings-landscape") { Landscape(it) }

        stepperButton("Kenar boşluğu", "Artır").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Kaydet").assertIsDisplayed()
    }
}
