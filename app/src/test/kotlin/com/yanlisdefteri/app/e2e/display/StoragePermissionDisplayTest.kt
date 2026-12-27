package com.yanlisdefteri.app.e2e.display

import com.yanlisdefteri.app.e2e.paper.StoragePermissionE2eTest
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

// Depolama izni düğmeleri yatay, %200 yazı ve koyu temada görünür ve en az 48 dp kalır.

abstract class StoragePermissionDisplayAudit : StoragePermissionE2eTest() {
    private fun audit(
        canAskAgain: Boolean,
        code: String,
    ) {
        askToSave(canAskAgain)
        val report = ScreenAuditor(compose, listOf("Önizleme ve gönderme"), listOf(code)).audit()
        assertTrue(code, report.matched.any { it.code == code })
    }

    @Test
    @Covers("AKIS-29", "ONI-08")
    fun allowButtonStaysUsable() = audit(canAskAgain = true, code = "ONI-08")

    @Test
    @Covers("AKIS-29", "ONI-09")
    fun settingsButtonStaysUsable() = audit(canAskAgain = false, code = "ONI-09")
}

@Config(sdk = [28], qualifiers = "w640dp-h360dp-land-xhdpi")
class LandscapeStoragePermissionTest : StoragePermissionDisplayAudit()

@Config(sdk = [28], qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextStoragePermissionTest : StoragePermissionDisplayAudit()

@Config(sdk = [28], qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkStoragePermissionTest : StoragePermissionDisplayAudit()
