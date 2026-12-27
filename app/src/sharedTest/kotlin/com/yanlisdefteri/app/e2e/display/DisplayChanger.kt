package com.yanlisdefteri.app.e2e.display

enum class DisplayChange { LANDSCAPE, DARK_THEME, LARGE_FONT }

/** Telefonda sistem ayarlarını, JVM'de Robolectric niteleyicilerini değiştirir. */
interface DisplayChanger {
    fun apply(change: DisplayChange)

    fun revert(change: DisplayChange)
}
