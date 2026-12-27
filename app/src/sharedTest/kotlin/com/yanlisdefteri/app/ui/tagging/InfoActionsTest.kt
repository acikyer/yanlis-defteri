package com.yanlisdefteri.app.ui.tagging

import com.yanlisdefteri.app.testing.Covers
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InfoActionsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun open(gateway: FakeTaggingGateway = FakeTaggingGateway()) = TaggingTestHost(compose, gateway).open()

    @Test
    @Covers("SOR-10")
    fun sor10ReasonSelectsOneAndSecondTapClears() {
        val host = open()

        host.scrollAndTap("İşlem hatası")
        compose.onNodeWithText("İşlem hatası").assertIsSelected()
        host.scrollAndTap("Süre")
        compose.onNodeWithText("Süre").assertIsSelected()
        compose.onNodeWithText("İşlem hatası").assertIsNotSelected()
        host.scrollAndTap("Süre")

        compose.onNodeWithText("Süre").assertIsNotSelected()
    }

    @Test
    fun sor11AskTeacherTogglesAndIsSaved() {
        val host = open()

        compose.onNodeWithText("Öğretmene sor").performScrollTo().assertIsOff().performClick().assertIsOn()
        compose.onNodeWithText("Öğretmene sor").performClick().assertIsOff().performClick()
        host.tap("Kaydet")

        assertEquals(true, host.gateway.saved.single().second)
    }

    @Test
    fun sor12TakePhotoAttachesCameraResultOnce() {
        val host = open()

        host.scrollAndTap("Çözümü ekle")
        host.tap("Fotoğraf çek")
        assertEquals(1, host.cameraRequests)
        host.cameraReturns("/tmp/cozum.jpg")

        assertEquals(listOf(SolutionSource.CameraFile("/tmp/cozum.jpg")), host.gateway.attached)
        compose.onNodeWithText("Çözümü gör").performScrollTo().assertIsDisplayed()
        assertEquals(null, host.navController.currentBackStackEntry?.savedStateHandle?.get<String?>("captured_photo_path"))
        assertTrue(host.gateway.saved.isEmpty())
    }

    @Test
    fun sor12GalleryAttachesPickedPhoto() {
        val host = open()

        host.scrollAndTap("Çözümü ekle")
        host.tap("Galeriden seç")

        assertEquals(1, host.pickerRequests)
        val source = host.gateway.attached.single() as SolutionSource.Gallery
        assertEquals(PICKED_URI, source.uri.toString())
    }

    @Test
    fun sor12ViewerReplacesAndRemovesSolutionAfterConfirm() {
        val host = open(FakeTaggingGateway(SAMPLE_INFO.copy(solutionPath = samplePhoto("old"))))

        host.scrollAndTap("Çözümü gör")
        compose.waitUntil { compose.onAllNodesWithText("Yükleniyor").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithContentDescription("Çözüm fotoğrafı").assertIsDisplayed()
        host.tap("Çözümü değiştir")
        host.tap("Galeriden seç")
        assertEquals(1, host.gateway.attached.size)

        host.scrollAndTap("Çözümü gör")
        host.tap("Çözümü sil")
        host.tap("Vazgeç")
        assertEquals(0, host.gateway.removed)
        host.tap("Çözümü sil")
        host.tap("Sil")

        assertEquals(1, host.gateway.removed)
        compose.onNodeWithText("Çözümü ekle").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun sor12FailedPhotoCanBeRetriedWithTheSameSource() {
        val host = open()
        host.gateway.writeFails = true
        host.scrollAndTap("Çözümü ekle")
        host.tap("Galeriden seç")
        compose.onNodeWithText("Çözüm fotoğrafı kaydedilemedi. Yeniden dene.").assertIsDisplayed()

        host.gateway.writeFails = false
        host.tap("Yeniden dene")

        assertEquals(PICKED_URI, (host.gateway.attached.single() as SolutionSource.Gallery).uri.toString())
        assertEquals(1, host.pickerRequests)
        compose.onNodeWithText("Yeniden dene").assertDoesNotExist()
    }

    @Test
    fun sor12UnreadableGalleryPhotoCanBeGivenUp() {
        val host = open()
        host.gateway.attachError = SecurityException("izin yok")
        host.scrollAndTap("Çözümü ekle")
        host.tap("Galeriden seç")
        compose.onNodeWithText("Görsel okunamıyor", substring = true).assertIsDisplayed()

        host.tap("Vazgeç")

        compose.onNodeWithText("Yeniden dene").assertDoesNotExist()
        assertTrue(host.gateway.attached.isEmpty())
    }

    @Test
    fun sor19FailedRemovalKeepsSolutionAndExplains() {
        val host = open(FakeTaggingGateway(SAMPLE_INFO.copy(solutionPath = samplePhoto("keep"))))
        host.gateway.writeFails = true

        host.scrollAndTap("Çözümü gör")
        host.tap("Çözümü sil")
        host.tap("Sil")

        compose.onNodeWithText("Çözüm fotoğrafı silinemedi. Yeniden dene.").assertIsDisplayed()
        compose.onNodeWithText("Çözümü gör").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun sor12MissingCameraPhotoOffersOnlyGivingUp() {
        val host = open()
        host.gateway.missingFiles += "/tmp/kayip.jpg"
        host.scrollAndTap("Çözümü ekle")
        host.tap("Fotoğraf çek")
        host.cameraReturns("/tmp/kayip.jpg")
        compose.onNodeWithText("Fotoğraf bulunamadı, yeniden çek.").assertIsDisplayed()
        compose.onNodeWithText("Yeniden dene").assertDoesNotExist()

        host.tap("Vazgeç")

        compose.onNodeWithText("Fotoğraf bulunamadı, yeniden çek.").assertDoesNotExist()
    }
}
