package com.yanlisdefteri.app.ui.notebook

import android.util.Log
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update

internal const val STOP_TIMEOUT = 5_000L

internal sealed interface Loaded {
    data object Pending : Loaded

    data object Failed : Loaded

    data class Questions(
        val list: List<NotebookQuestion>,
    ) : Loaded
}

/** Hata sonrası `retry` kaynağa yeniden bağlanır. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class RetryableQuestions(
    source: NotebookSource,
) {
    private val attempt = MutableStateFlow(0)

    val flow: Flow<Loaded> =
        attempt.flatMapLatest {
            source.questions
                .map<List<NotebookQuestion>, Loaded> { Loaded.Questions(it) }
                .onStart { emit(Loaded.Pending) }
                .catch { error ->
                    reportFailure(error)
                    emit(Loaded.Failed)
                }
        }

    fun retry() = attempt.update { it + 1 }
}

/** Kullanıcıya ekranda söylenir; günlükte yalnız hata türü kalır, soru içeriği yazılmaz. */
internal fun reportFailure(error: Throwable) {
    Log.w("Notebook", error.javaClass.name)
}
