package com.yanlisdefteri.app.ui.notebook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.testing.TODAY
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.drawnQuestion
import com.yanlisdefteri.app.testing.sampleQuestions
import com.yanlisdefteri.app.testing.testCurriculum
import com.yanlisdefteri.app.ui.components.LocalImageDispatcher
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.notebook.EntryFilter
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertTrue

fun drawnSamples(): List<NotebookQuestion> = sampleQuestions { drawnQuestion("soru-$it", if (it == "2") 1200 else 320) }

fun readyState(
    all: List<NotebookQuestion> = drawnSamples(),
    filter: EntryFilter = EntryFilter(),
    selection: List<String> = emptyList(),
) = NotebookUiState.Ready(all, filter.matching(all, TODAY), filter, selection, TODAY, curriculum = testCurriculum)

/** Görseller eşzamanlı çözülür ki ekran görüntüsünde boş kalmasın. */
@Composable
fun SynchronousImages(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalImageDispatcher provides Dispatchers.Unconfined,
        LocalFilterDispatcher provides Dispatchers.Unconfined,
        content = content,
    )
}

fun ComposeContentTestRule.capture(
    name: String,
    content: @Composable () -> Unit,
) {
    val files = captureScreen(name) { SynchronousImages(content) }
    assertTrue(files.all { it.length() > 0 })
}

fun ComposeContentTestRule.show(content: @Composable () -> Unit) =
    setContent { YanlisDefteriTheme { SynchronousImages { Box(Modifier.background(AppTheme.colors.background)) { content() } } } }

/** 360x640 ekran ve 1,5 yazı ölçeği. */
@Composable
fun SmallLargeText(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, 1.5f)) {
        Box(Modifier.size(360.dp, 640.dp)) { content() }
    }
}
