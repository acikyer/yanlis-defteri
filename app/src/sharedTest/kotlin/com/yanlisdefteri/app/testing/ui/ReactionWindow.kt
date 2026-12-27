package com.yanlisdefteri.app.testing.ui

import com.yanlisdefteri.app.testing.system.onRobolectric

private const val DEVICE_MILLIS = 1_500L

/** Yoklayıcının tepki bekleme süresi; yavaş sanal telefonda kısa süre çalışan düğmeyi sessiz sayar. */
fun reactionWindow(robolectricMillis: Long = 100): Long = if (onRobolectric) robolectricMillis else DEVICE_MILLIS
