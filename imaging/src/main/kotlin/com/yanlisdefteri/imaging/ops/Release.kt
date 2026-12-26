package com.yanlisdefteri.imaging.ops

import org.opencv.core.Mat

// crossinline: a non local return would skip the flag and release a mat that was handed out
inline fun <T> Mat.releaseOnFailure(crossinline block: () -> T): T {
    var done = false
    try {
        return block().also { done = true }
    } finally {
        if (!done) release()
    }
}
