package com.yanlisdefteri.app.processing

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

// Porttan sızan zaman aşımı da CancellationException'dır; yalnız coroutine'in kendi iptali fırlatılır.
internal suspend fun ensureActiveOrCleanUp(cleanup: suspend () -> Unit = {}) {
    val context = currentCoroutineContext()
    if (!context.isActive) withContext(NonCancellable) { cleanup() }
    context.ensureActive()
}
