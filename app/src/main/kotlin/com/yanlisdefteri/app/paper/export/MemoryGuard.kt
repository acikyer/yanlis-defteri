package com.yanlisdefteri.app.paper.export

import java.io.IOException

/** Arayüz yalnız istisnaları yakalar; bellek hatasında da "yeniden dene" durumu gösterilsin. */
internal inline fun <T> memoryAsIo(
    message: String,
    block: () -> T,
): T =
    try {
        block()
    } catch (error: OutOfMemoryError) {
        throw IOException(message, error)
    }
