package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Rectangle

class ShortQuestionTest {
    @Test
    fun twoLineQuestionIsFlattenedWithTheHelpOfItsNeighbours() {
        val engine = Engines.engine
        val shot = Shot()
        val page = textPage()
        val box = photoBox(Rectangle(LEFT + 300, 340, 500, 30), shot, page.cols(), page.rows())
        val photo = shoot(page, shot)
        val result = engine.process(PhotoInput(photo, 26.0), EditRecipe(crop = box))
        assertTrue(result.flattened)
        listOf(page, photo).forEach { it.release() }
    }
}
