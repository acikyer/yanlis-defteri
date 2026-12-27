package com.yanlisdefteri.app.camera

const val HINT_STABLE_MILLIS = 500L

/** Uyarı kare kare titremesin diye yeni değer [HINT_STABLE_MILLIS] sürmeden gösterilmez. */
class HintStabilizer {
    private var shown: FrameHint? = null
    private var candidate: FrameHint? = null
    private var since = 0L

    fun update(
        hint: FrameHint,
        nowMillis: Long,
    ): FrameHint? {
        if (hint != candidate) {
            candidate = hint
            since = nowMillis
        }
        if (nowMillis - since >= HINT_STABLE_MILLIS) shown = hint
        return shown
    }
}
