package com.yanlisdefteri.app.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.ui.results.sampleImage
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class LocalImageTest {
    @get:Rule
    val compose = createComposeRule()

    private val cache get() = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir

    @Test
    fun decodeShrinksToTargetWithoutGoingBelowIt() {
        val path = sampleImage("buyuk", listOf("Soru"))

        val bitmap = checkNotNull(decodeSampledBitmap(path, 100, 100))

        assertEquals(120, bitmap.width)
        assertEquals(138, bitmap.height)
    }

    @Test
    fun missingAndBrokenFilesDecodeToNothing() {
        val broken = File(cache, "bozuk.png").apply { writeText("görsel değil") }

        assertNull(decodeSampledBitmap(File(cache, "yok.png").absolutePath, 100, 100))
        assertNull(decodeSampledBitmap(broken.absolutePath, 100, 100))
    }

    @Test
    fun showsImageThenPlaceholderWhenPathChanges() {
        var path by mutableStateOf(sampleImage("gorsel", listOf("Soru")))
        compose.setContent {
            YanlisDefteriTheme {
                CompositionLocalProvider(LocalImageContext provides Dispatchers.Unconfined) {
                    LocalImage(path, Modifier.size(80.dp))
                }
            }
        }
        compose.onNodeWithTag(LOCAL_IMAGE_LOADED_TAG).assertExists()

        path = "/yok/silinmis.png"

        compose.onNodeWithTag(LOCAL_IMAGE_MISSING_TAG).assertExists()
        compose.onNodeWithTag(LOCAL_IMAGE_LOADED_TAG).assertDoesNotExist()
    }
}
