package com.yanlisdefteri.app.ui

import android.util.Log
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update

internal sealed interface Loaded<out T> {
    data object Pending : Loaded<Nothing>

    data object Failed : Loaded<Nothing>

    data class Value<T>(
        val value: T,
    ) : Loaded<T>
}

/** Hata sonrası `retry` kaynağa yeniden bağlanır. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class RetryableFlow<T>(
    source: Flow<T>,
) {
    private val attempt = MutableStateFlow(0)
    private var failed = false

    // Yeniden abonelikte Pending yayılmaz; yoksa ekrandaki içerik ve girilenler silinir.
    val flow: Flow<Loaded<T>> =
        attempt.flatMapLatest {
            source
                .map<T, Loaded<T>> { Loaded.Value(it) }
                .onStart {
                    if (failed) emit(Loaded.Pending)
                    failed = false
                }.catch { error ->
                    reportFailure(error)
                    failed = true
                    emit(Loaded.Failed)
                }
        }

    fun retry() = attempt.update { it + 1 }
}

/** Kullanıcıya ekranda söylenir; günlükte yalnız hata türü kalır, soru içeriği yazılmaz. */
internal fun reportFailure(error: Throwable) {
    Log.w("YanlisDefteri", error.javaClass.name)
}
