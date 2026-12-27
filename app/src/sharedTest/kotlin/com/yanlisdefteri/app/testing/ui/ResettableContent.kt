package com.yanlisdefteri.app.testing.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.ComposeContentTestRule

/** `setContent` bir testte bir kez çağrılabilir; dönen işlev ekranı ilk haline döndürür. */
fun ComposeContentTestRule.setResettableContent(content: @Composable () -> Unit): () -> Unit {
    var generation by mutableIntStateOf(0)
    setContent { key(generation) { content() } }
    return {
        runOnUiThread { generation++ }
        waitForIdle()
    }
}
