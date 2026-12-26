package com.yanlisdefteri.app.ui.paper

import android.util.Log
import kotlinx.coroutines.CancellationException

/** Hata log'a yazılır ve null döner; çağıran bunu ekranda söylemek zorundadır. */
@Suppress("TooGenericExceptionCaught") // Bağımlılıklar her türden hata atabilir; hiçbiri ekranı düşürmemeli.
internal inline fun <T> attempt(
    what: String,
    block: () -> T,
): T? =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("Paper", what, e)
        null
    }
