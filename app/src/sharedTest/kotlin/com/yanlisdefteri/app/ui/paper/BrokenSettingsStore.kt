package com.yanlisdefteri.app.ui.paper

import com.yanlisdefteri.app.paper.PaperSettingsStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import java.io.IOException

/** [failing] iken okuma hata verir; [gate] açılana kadar bekler. */
class BrokenSettingsStore(
    private val backing: PaperSettingsStore,
) : PaperSettingsStore by backing {
    var failing = true
    var gate: CompletableDeferred<Unit>? = null

    override val settings =
        flow {
            gate?.await()
            if (failing) throw IOException("okunamadı")
            emit(backing.settings.first())
        }
}
