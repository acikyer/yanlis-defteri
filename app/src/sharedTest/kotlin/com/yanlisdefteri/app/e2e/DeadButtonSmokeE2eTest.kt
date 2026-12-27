package com.yanlisdefteri.app.e2e // kural-muaf(KT_EMPTY_TEST): assert AppE2eTest.probe içindedir

import android.Manifest
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.testing.system.grantOnDevice
import org.junit.Test
import org.junit.runner.RunWith

/** Telefonda koşan küçük ölü düğme yoklaması; tamamı `app/src/test` içindeki DeadButtonE2eTest'tedir. */
@RunWith(AndroidJUnit4::class)
class DeadButtonSmokeE2eTest : AppE2eTest() {
    @Test
    @Seeded(Seed.EMPTY)
    fun emptyHome() {
        // Kamera ve galeri yoklaması tam koşudadır; burada telefonda dış uygulama açılmaz.
        val allowed =
            mapOf(
                "Fotoğraf çek" to "DeadButtonE2eTest yoklar",
                "Galeri" to "DeadButtonE2eTest yoklar",
                "Soru ekle" to "DeadButtonE2eTest yoklar",
                "Ana ekran" to "Zaten seçili olan seçili kalır",
            )

        grantOnDevice(Manifest.permission.CAMERA)
        probe(allowed, ::launchHome)
    }
}
