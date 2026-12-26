package com.yanlisdefteri.app.testing

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onLast
import androidx.core.view.drawToBitmap
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.platform.io.PlatformTestStorageRegistry
import com.yanlisdefteri.app.ui.components.LocalImageDispatcher
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.Dispatchers
import java.io.File

/** Ekranı açık ve koyu temada `<ad>-light.png` ve `<ad>-dark.png` olarak yazar. */
fun ComposeContentTestRule.captureScreen(
    name: String,
    prepare: () -> Unit = {},
    content: @Composable () -> Unit,
): List<File> {
    var dark by mutableStateOf(false)
    setContent {
        YanlisDefteriTheme(darkTheme = dark) {
            CompositionLocalProvider(LocalImageDispatcher provides Dispatchers.Unconfined) {
                Box(Modifier.fillMaxSize().background(AppTheme.colors.background)) { content() }
            }
        }
    }
    prepare()
    return listOf("light", "dark").map { theme ->
        runOnUiThread { dark = theme == "dark" }
        waitForIdle()
        val bitmap = topRootBitmap()
        File(screenshotDirectory(), "$name-$theme.png").also { file ->
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            publish(file)
        }
    }
}

private fun ComposeContentTestRule.topRootBitmap(): Bitmap {
    val roots = onAllNodes(isRoot())
    if (roots.fetchSemanticsNodes().size == 1) return roots.onLast().captureToImage().asAndroidBitmap()
    // Robolectric ikinci pencereyi PixelCopy ile boş verir; görünüm doğrudan çizilir.
    val view = (roots.fetchSemanticsNodes().last().root as ViewRootForTest).view
    return runOnIdle { view.drawToBitmap() }
}

private fun screenshotDirectory(): File {
    val directory =
        if (Build.FINGERPRINT == "robolectric") {
            File("build/screenshots")
        } else {
            File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "screenshots")
        }
    check(directory.isDirectory || directory.mkdirs()) { "Ekran görüntüsü klasörü açılamadı: $directory" }
    return directory
}

// Uygulama verisi her testte silindiği için CI'a giden kopya test deposuna yazılır.
private fun publish(file: File) {
    if (Build.FINGERPRINT == "robolectric") return
    PlatformTestStorageRegistry.getInstance().openOutputFile(file.name).use { output ->
        file.inputStream().use { it.copyTo(output) }
    }
}
