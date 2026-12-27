package com.yanlisdefteri.app.ui.camera

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val EXIT_TIMEOUT_MS = 5_000L

/** Çıkış isteğini süren çekim bitene kadar bekletir; [onReady] false dönerse karar kullanıcıdadır ve istek durur. */
internal class ExitGate(
    private val scope: CoroutineScope,
    private val onTimeout: () -> Unit,
    private val onReady: (CameraExit) -> Boolean,
) {
    private var pending: CameraExit? = null
    private var timeout: Job? = null

    fun request(
        exit: CameraExit,
        busy: Boolean,
    ) {
        val waiting = pending != null
        pending = exit
        if (!busy) {
            open()
        } else if (!waiting) {
            timeout =
                scope.launch {
                    delay(EXIT_TIMEOUT_MS)
                    onTimeout()
                    open()
                }
        }
    }

    /** Bekleyen istek yoksa hiçbir şey yapmaz. */
    fun open() {
        val exit = pending ?: return
        if (onReady(exit)) clear() else timeout?.cancel()
    }

    fun clear() {
        pending = null
        timeout?.cancel()
    }
}
