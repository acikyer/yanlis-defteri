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

/** A mat that is replaced step by step; whichever is current is released when a step fails. */
class Owned(
    var mat: Mat,
) {
    fun swap(next: Mat) {
        mat.release()
        mat = next
    }
}

inline fun <T> Mat.owned(crossinline block: (Owned) -> T): T {
    val held = Owned(this)
    var done = false
    try {
        return block(held).also { done = true }
    } finally {
        if (!done) held.mat.release()
    }
}
