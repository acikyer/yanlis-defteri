package com.yanlisdefteri.imaging.ops

import org.opencv.core.Mat

// catch rather than a finally flag, which a non local return from [block] would skip
@Suppress("TooGenericExceptionCaught")
inline fun <T> Mat.releaseOnFailure(block: () -> T): T =
    try {
        block()
    } catch (e: Throwable) {
        release()
        throw e
    }
