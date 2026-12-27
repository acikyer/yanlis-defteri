package com.yanlisdefteri.app.settings

/** Fotoğraf işleme sırasını [block] bitene kadar durdurur; geri yükleme bunun içinde koşar. */
interface ProcessingGate {
    suspend fun <T> whilePaused(block: suspend () -> T): T
}

/** Arka planda fotoğraf işleyen bir iş olmadığında: durdurulacak sıra yok. */
object NoBackgroundProcessing : ProcessingGate {
    override suspend fun <T> whilePaused(block: suspend () -> T): T = block()
}
