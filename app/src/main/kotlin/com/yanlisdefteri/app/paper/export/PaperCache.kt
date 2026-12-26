package com.yanlisdefteri.app.paper.export

import android.util.Log
import java.io.File
import java.util.concurrent.TimeUnit

private const val TAG = "PaperCache"

// Açık önizleme, paylaşma ve yazdırma işleri bundan çok daha kısa sürer.
private const val KEEP_HOURS = 24L

/** Eski üretimleri ve süreç ölünce kalan yarım dosyaları siler; yakın zamanda yazılanlara dokunmaz. */
internal fun pruneGenerations(
    directory: File,
    now: Long,
) {
    directory
        .listFiles()
        .orEmpty()
        .filter { entry -> entry.walk().maxOf { it.lastModified() } < now - TimeUnit.HOURS.toMillis(KEEP_HOURS) }
        .forEach(::deleteTree)
}

internal fun deleteTree(entry: File) {
    if (!entry.deleteRecursively()) Log.w(TAG, "Eski kâğıt dosyası silinemedi: ${entry.name}")
}
