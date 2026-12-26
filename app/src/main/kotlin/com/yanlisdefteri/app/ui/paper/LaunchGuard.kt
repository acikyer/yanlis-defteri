package com.yanlisdefteri.app.ui.paper

private const val DOUBLE_TAP_MS = 1_000L

/** Dış ekran açılmadan gelen ikinci dokunuşu yok sayar. */
internal class LaunchGuard {
    private var last: Long? = null

    fun tryLaunch(now: Long): Boolean {
        val previous = last
        if (previous != null && now - previous < DOUBLE_TAP_MS) return false
        last = now
        return true
    }
}
