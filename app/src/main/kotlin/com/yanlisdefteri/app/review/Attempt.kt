package com.yanlisdefteri.app.review

import android.util.Log
import kotlin.coroutines.cancellation.CancellationException

private const val TAG = "Review"

/** Hata kayda geçer ve null döner; çağıran bunu kullanıcıya gösterir. */
@Suppress("TooGenericExceptionCaught") // Gateway uygulamasının hata türü sözleşmede yok.
internal suspend fun <T : Any> attempt(
    action: String,
    block: suspend () -> T,
): T? =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "$action başarısız", e)
        null
    }
