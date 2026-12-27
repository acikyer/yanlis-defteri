package com.yanlisdefteri.app.e2e.paper

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.view.View
import android.view.ViewGroup
import androidx.camera.camera2.Camera2Config
import androidx.camera.core.CameraXConfig
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.e2e.AppE2eTest
import com.yanlisdefteri.app.testing.Covers
import org.junit.After
import org.junit.Assert.assertNotSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.Executor

/** Robolectric'te kamera olmadığı için ilk açılış gerçekten başarısız olur. */
@RunWith(AndroidJUnit4::class)
class CameraRetryE2eTest : AppE2eTest() {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val held = mutableListOf<Runnable>()

    @Before
    fun phoneHasACameraThatFails() {
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_CAMERA_ANY, true)
        shadowOf(context as Application).grantPermissions(Manifest.permission.CAMERA)
        ProcessCameraProvider.shutdown()
    }

    @After
    fun releaseCamera() {
        ProcessCameraProvider.shutdown()
    }

    private fun preview(): PreviewView? {
        var found: PreviewView? = null
        onActivity { found = find(it.window.decorView) }
        return found
    }

    private fun find(view: View): PreviewView? =
        when (view) {
            is PreviewView -> view
            is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { find(view.getChildAt(it)) }
            else -> null
        }

    @Test
    @Covers("KRK-09")
    fun retryOpensTheCameraAgain() {
        launchHome()
        tap("Karekod oku")
        val first = checkNotNull(preview())
        waitText("Kamera açılamadı")
        // Yeni açılışın başladığı, CameraX'in iş vermesinden anlaşılır; iş tutulunca açılış sürer durur.
        ProcessCameraProvider.shutdown()
        ProcessCameraProvider.configureInstance(
            CameraXConfig.Builder
                .fromConfig(Camera2Config.defaultConfig())
                .setCameraExecutor(Executor { held.add(it) })
                .build(),
        )

        click("Yeniden dene")

        waitUntil { held.isNotEmpty() }
        waitText("Karekodu kameraya gösterin")
        absent("Kamera açılamadı")
        assertNotSame(first, checkNotNull(preview()))
    }
}
