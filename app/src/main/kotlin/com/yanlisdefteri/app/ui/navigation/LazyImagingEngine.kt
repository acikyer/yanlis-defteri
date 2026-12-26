package com.yanlisdefteri.app.ui.navigation

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.imaging.ImagingEngine
import com.yanlisdefteri.imaging.PhotoInput
import com.yanlisdefteri.imaging.PhotoQuality
import com.yanlisdefteri.imaging.ProcessedImage
import org.opencv.core.Mat

/** OpenCV uygulama açılışında değil, ilk görüntü işinde yüklensin. */
internal class LazyImagingEngine(
    provider: () -> ImagingEngine,
) : ImagingEngine {
    private val engine by lazy(provider)

    /** Motor kurulunca OpenCV yüklenmiş olur; Mat motordan önce üretilecekse çağrılır. */
    fun load() {
        engine
    }

    override fun measure(photo: PhotoInput): PhotoQuality = engine.measure(photo)

    override fun detectQuarterTurns(photo: PhotoInput): Int = engine.detectQuarterTurns(photo)

    override fun proposeRegions(
        photo: PhotoInput,
        quarterTurns: Int,
    ): List<NormRect> = engine.proposeRegions(photo, quarterTurns)

    override fun snapCrop(
        photo: PhotoInput,
        quarterTurns: Int,
        approx: NormRect,
    ): NormRect = engine.snapCrop(photo, quarterTurns, approx)

    override fun process(
        photo: PhotoInput,
        recipe: EditRecipe,
    ): ProcessedImage = engine.process(photo, recipe)

    override fun contentHash(image: Mat): ByteArray = engine.contentHash(image)

    override fun similarity(
        a: ByteArray,
        b: ByteArray,
    ): Double = engine.similarity(a, b)
}
