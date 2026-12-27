package com.yanlisdefteri.app.ui.components

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.drawnQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class QuestionImageLoaderTest {
    @Test
    fun decodesSampledToTargetWidthAndCaches() {
        val key = QuestionImageLoader.key(drawnQuestion("sampled"), 300)

        val bitmap = QuestionImageLoader.load(key)

        assertEquals(360, bitmap?.width)
        assertSame(bitmap, QuestionImageLoader.load(key))
    }

    @Test
    fun changedFileGetsANewKey() {
        val path = drawnQuestion("changing")
        val before = QuestionImageLoader.key(path, 720)
        assertNotNull(QuestionImageLoader.load(before))

        File(path).setLastModified(before.modified + 5_000)
        val after = QuestionImageLoader.key(path, 720)

        assertNotEquals(before, after)
        assertNull(QuestionImageLoader.cached(after))
    }

    @Test
    fun missingOrBrokenFileGivesNull() {
        assertNull(QuestionImageLoader.load(QuestionImageLoader.key("/yok/dosya.png", 100)))
        val broken = File(drawnQuestion("broken")).apply { writeText("görsel değil") }
        assertNull(QuestionImageLoader.load(QuestionImageLoader.key(broken.path, 100)))
    }

    @Test
    fun ratioComesFromTheFileAndFollowsARewrite() {
        val path = drawnQuestion("ratio", 360)
        assertEquals(0.5f, QuestionImageLoader.ratio(path))
        val before = File(path).lastModified()

        drawnQuestion("ratio", 1440)
        File(path).setLastModified(before + 5_000)

        assertEquals(2f, QuestionImageLoader.ratio(path))
    }

    @Test
    fun ratioOfAMissingOrBrokenFileIsNull() {
        assertNull(QuestionImageLoader.ratio("/yok/dosya.png"))
        val broken = File(drawnQuestion("broken-ratio")).apply { writeText("görsel değil") }
        assertNull(QuestionImageLoader.ratio(broken.path))
    }

    @Test
    fun sampleSizeAlsoLimitsVeryTallImages() {
        assertEquals(1, QuestionImageLoader.sampleSize(1000, 1000, 800))
        assertEquals(4, QuestionImageLoader.sampleSize(4000, 3000, 1000))
        assertEquals(4, QuestionImageLoader.sampleSize(1000, 40_000, 900))
    }
}
