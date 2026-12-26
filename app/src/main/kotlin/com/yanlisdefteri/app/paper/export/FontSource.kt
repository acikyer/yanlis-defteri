package com.yanlisdefteri.app.paper.export

import android.content.res.AssetManager

/** PDF'e gömülecek TrueType dosyaları. */
interface FontSource {
    fun regular(): ByteArray

    fun bold(): ByteArray
}

class AssetFontSource(
    private val assets: AssetManager,
) : FontSource {
    override fun regular(): ByteArray = read("fonts/LiberationSans-Regular.ttf")

    override fun bold(): ByteArray = read("fonts/LiberationSans-Bold.ttf")

    private fun read(path: String): ByteArray = assets.open(path).use { it.readBytes() }
}
