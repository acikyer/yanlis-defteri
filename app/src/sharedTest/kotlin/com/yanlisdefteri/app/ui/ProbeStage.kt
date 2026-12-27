package com.yanlisdefteri.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import com.yanlisdefteri.app.testing.ui.setResettableContent
import com.yanlisdefteri.app.ui.components.LocalImageDispatcher
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.Dispatchers

// Geri çağrılar ve sistem pencereleri görünür yazıya döner; hiçbir yere bağlı olmayan düğme sessiz kalır.
fun ComposeContentTestRule.setStage(
    configure: SystemSpy.() -> Unit = {},
    content: @Composable (log: (String) -> Unit) -> Unit,
): () -> Unit =
    setResettableContent {
        val events = remember { mutableStateListOf<String>() }
        val log: (String) -> Unit = remember { { events.add(it) } }
        val system = remember { SystemSpy().apply(configure).apply { onEvent = log } }
        system.Provide {
            YanlisDefteriTheme {
                CompositionLocalProvider(LocalImageDispatcher provides Dispatchers.Unconfined) {
                    Box(Modifier.fillMaxSize().background(AppTheme.colors.background)) {
                        content(log)
                        Text(events.joinToString())
                    }
                }
            }
        }
    }
