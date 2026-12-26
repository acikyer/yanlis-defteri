package com.yanlisdefteri.app.ui.paper

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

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

/** Okuma hatası ekranı düşürmez, null olarak gelir; yeniden denemek için akış yeniden dinlenir. */
internal fun <T : Any> Flow<T>.orNullOnFailure(what: String): Flow<T?> =
    map<T, T?> { it }.catch { failure ->
        if (failure !is Exception) throw failure
        Log.e("Paper", what, failure)
        emit(null)
    }
