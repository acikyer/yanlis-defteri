package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HashTest {
    private val engine = Engines.engine

    private fun hashOf(
        page: org.opencv.core.Mat,
        shot: Shot,
    ): ByteArray = engine.contentHash(engine.process(PhotoInput(shoot(page, shot), 26.0), EditRecipe()).image)

    @Test
    fun hashHas256BitsAndMatchesItself() {
        val hash = engine.contentHash(textPage())
        assertEquals(32, hash.size)
        assertEquals(1.0, engine.similarity(hash, hash), 0.0)
    }

    @Test
    fun twoPhotosOfOneQuestionAreCloserThanDifferentQuestions() {
        val first = hashOf(figurePage(), Shot())
        val again = hashOf(figurePage(), Shot(angle = -4.0, pitch = -5.0, curl = 35.0, shade = 0.15, seed = 99))
        val other =
            hashOf(
                canvas {
                    paragraph(OTHER_SENTENCES, 300, 90)
                    fillRect(900, 700, 300, 300)
                },
                Shot(),
            )
        val same = engine.similarity(first, again)
        val different = engine.similarity(first, other)
        assertTrue("same=$same different=$different", same >= 0.85 && different <= 0.72)
    }
}
