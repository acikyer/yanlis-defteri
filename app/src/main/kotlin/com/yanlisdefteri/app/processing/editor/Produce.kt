package com.yanlisdefteri.app.processing.editor

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** Sonuç beklerken gelen iptal, üretilen kaynağı sahipsiz bırakmasın. */
internal suspend fun <T : AutoCloseable> CoroutineDispatcher.produce(block: () -> T): T {
    var made: T? = null
    var delivered = false
    try {
        withContext(this) { made = block() }
        delivered = true
    } finally {
        if (!delivered) made?.close()
    }
    return checkNotNull(made)
}
