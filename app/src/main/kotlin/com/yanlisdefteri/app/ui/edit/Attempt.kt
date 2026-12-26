package com.yanlisdefteri.app.ui.edit

import kotlin.coroutines.cancellation.CancellationException

// Gateway her türden hata atabilir; hepsi ekranda "yeniden dene" durumuna döner.
@Suppress("TooGenericExceptionCaught")
internal suspend fun <T> attempt(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
