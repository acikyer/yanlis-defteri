package com.yanlisdefteri.app.e2e

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val OFF_SCREEN = "Ekran dışında ya da boyutu sıfır: 'Say'"

/** Kaydırma alanından büyük öğe yalnız bütün parçaları kaydırılarak görülebiliyorsa geçer. */
@RunWith(AndroidJUnit4::class)
class ScreenAuditorScrollTest {
    @get:Rule
    val compose = createComposeRule()

    private fun audit(content: @Composable () -> Unit) {
        compose.setContent { Box(Modifier.fillMaxSize()) { content() } }
        ScreenAuditor(compose, listOf("Örnek"), emptyList(), sampleValues, catalog = sampleCatalog).audit()
    }

    private fun failureOf(content: @Composable () -> Unit): String =
        assertThrows(AssertionError::class.java) { audit(content) }.message.orEmpty()

    @Composable
    private fun Tall() {
        Box(Modifier.width(100.dp).height(250.dp).clickable {}.semantics { contentDescription = "Say" })
    }

    @Composable
    private fun Viewport(
        height: Int,
        content: @Composable () -> Unit,
    ) {
        Column(Modifier.height(height.dp).verticalScroll(rememberScrollState())) { content() }
    }

    @Test
    fun itemTallerThanItsViewportPassesWhenEveryPartScrollsIntoView() {
        audit { Viewport(100) { Tall() } }
    }

    @Test
    fun tallItemInLazyListPasses() {
        audit { LazyColumn(Modifier.height(100.dp)) { item { Tall() } } }
    }

    @Test
    fun tallItemWithAnUnreachableEndFails() {
        val message =
            failureOf {
                Viewport(100) {
                    Box(Modifier.height(200.dp).clipToBounds()) {
                        Box(Modifier.wrapContentHeight(Alignment.Top, unbounded = true)) { Tall() }
                    }
                }
            }

        assertTrue(message, message.contains(OFF_SCREEN))
    }

    @Test
    fun tallItemCutOffWithoutScrollingFails() {
        val message =
            failureOf {
                Box(Modifier.height(100.dp).clipToBounds()) {
                    Box(Modifier.wrapContentHeight(Alignment.Top, unbounded = true)) { Tall() }
                }
            }

        assertTrue(message, message.contains(OFF_SCREEN))
    }

    @Test
    fun reachableTallItemDoesNotMaskItsUnreachableNamesake() {
        val message =
            failureOf {
                Viewport(100) {
                    Tall()
                    Box(Modifier.height(200.dp).clipToBounds()) {
                        Box(Modifier.wrapContentHeight(Alignment.Top, unbounded = true)) { Tall() }
                    }
                }
            }

        assertEquals(message, 1, message.lines().count { it.startsWith("- $OFF_SCREEN") })
    }

    @Test
    fun tallItemInViewportUnder48dpFails() {
        val message = failureOf { Viewport(40) { Tall() } }

        assertTrue(message, message.contains("'Say'"))
    }
}
