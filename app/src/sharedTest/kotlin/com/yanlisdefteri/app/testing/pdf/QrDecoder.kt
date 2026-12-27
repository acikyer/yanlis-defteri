package com.yanlisdefteri.app.testing.pdf

import android.graphics.Bitmap
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.qrcode.QRCodeMultiReader

object QrDecoder {
    fun decode(bitmap: Bitmap): List<String> {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val image = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bitmap.width, bitmap.height, pixels)))
        val hints = mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.CHARACTER_SET to "UTF-8")
        return try {
            QRCodeMultiReader().decodeMultiple(image, hints).map { it.text }
        } catch (none: NotFoundException) {
            // ZXing "karekod yok" durumunu yalnız bu istisnayla bildirir.
            checkNotNull(none)
            emptyList()
        }
    }
}
