package com.yanlisdefteri.app.ui.icons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppIconsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun everyIconIsParsedAndDrawn() {
        val icons = AppIcons.all
        assertEquals(37, icons.map { it.name }.toSet().size)
        assertTrue(icons.all { (it.root.iterator().next() as VectorPath).pathData.size > 1 })

        compose.captureScreen("gallery-icons") {
            Column(Modifier.padding(20.dp)) {
                icons.chunked(6).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        row.forEach { Icon(it, it.name, Modifier.padding(vertical = 10.dp).size(36.dp), AppTheme.colors.ink) }
                    }
                }
            }
        }
    }
}
