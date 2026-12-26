package com.yanlisdefteri.app.camera

/** Önizleme FILL_CENTER çizildiği için kare görünümü kaplayacak kadar büyütülüp ortadan kırpılır. */
fun mapToView(
    point: FramePoint,
    frameWidth: Int,
    frameHeight: Int,
    viewWidth: Float,
    viewHeight: Float,
): FramePoint {
    val scale = maxOf(viewWidth / frameWidth, viewHeight / frameHeight)
    return FramePoint(
        point.x * scale - (frameWidth * scale - viewWidth) / 2f,
        point.y * scale - (frameHeight * scale - viewHeight) / 2f,
    )
}
