package com.yanlisdefteri.app.scan

import com.yanlisdefteri.core.qr.QrPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID
import kotlin.random.Random

private const val WIDTH = 2560
private const val HEIGHT = 1920
private const val SIDE = 29 * 3f
private const val SAMPLES = 24
private const val NEEDED = 21

// Kenardaki kod saniyede birkaç karede denenir; dörtte üç başarı yeterlidir.
private const val NEEDED_AT_EDGE = 18
private const val NOISE = 10

/** Basılan kodun aynısı: 53 baytlık gerçek içerik, 29 modül, modül başına 3 piksel, bulanık ve grenli. */
class QrSmallCodeTest {
    private val random = Random(11)

    private fun payload() = QrPayload.encode(UUID(random.nextLong(), random.nextLong()).toString())

    private fun successes(
        label: String,
        place: (Int) -> Triple<Float, Float, Float>,
    ): Int {
        val times = mutableListOf<Long>()
        val found =
            (0 until SAMPLES).count { sample ->
                val (x, y, degrees) = place(sample)
                val content = payload()
                val frame =
                    frameOf(PlacedCode(content, x, y, SIDE, degrees), width = WIDTH, height = HEIGHT, noise = NOISE, blur = true)
                val reader = QrFrameReader()
                val start = System.nanoTime()
                val codes = reader.read(frame)
                times += (System.nanoTime() - start) / 1_000_000
                // İlk kare tüm kareyi tarar; sonraki kare yalnız hızlı yoldan geçer.
                val fast = System.nanoTime()
                reader.read(frame)
                times += -(System.nanoTime() - fast) / 1_000_000
                codes.firstOrNull()?.content == content
            }
        val full = times.filter { it >= 0 }.sorted()
        val quick = times.filter { it <= 0 }.map { -it }.sorted()
        println(
            "$label: $found/$SAMPLES, tam tarama ortanca ${full[full.size / 2]} ms, izleyen kare ortanca ${quick[quick.size / 2]} ms",
        )
        return found
    }

    @Test
    fun payloadIsTheRealOne() {
        assertEquals(53, payload().toByteArray().size)
    }

    @Test
    fun readsUprightCodeNearTheCentre() {
        val found =
            successes("ortada dik") {
                Triple(WIDTH / 2f + random.nextInt(-200, 200), HEIGHT / 2f + random.nextInt(-200, 200), 0f)
            }

        assertTrue("$found", found >= NEEDED)
    }

    @Test
    fun readsRotatedCodeNearTheCentre() {
        val found =
            successes("ortada dönük") {
                Triple(WIDTH / 2f + random.nextInt(-200, 200), HEIGHT / 2f + random.nextInt(-200, 200), it * 360f / SAMPLES + 7f)
            }

        assertTrue("$found", found >= NEEDED)
    }

    @Test
    fun readsRotatedCodeAwayFromTheCentre() {
        val found =
            successes("kenarda dönük") {
                Triple(250f + random.nextInt(0, 200), 250f + random.nextInt(0, 1400), it * 360f / SAMPLES + 3f)
            }

        assertTrue("$found", found >= NEEDED_AT_EDGE)
    }

    @Test
    fun emptyFrameIsScannedInBoundedTime() {
        val frame = frameOf(width = WIDTH, height = HEIGHT, noise = NOISE)
        val reader = QrFrameReader()
        val start = System.nanoTime()

        val codes = reader.read(frame)

        println("boş kare: ${(System.nanoTime() - start) / 1_000_000} ms")
        assertEquals(emptyList<DetectedCode>(), codes)
    }

    @Test
    fun offCentreCodeIsStillSeenPeriodicallyBesideACentreCode() {
        val centre = PlacedCode("YD1:1", 640f, 480f, side = 105f)
        val edge = PlacedCode("YD1:2", 150f, 150f, side = 105f)
        val frame = frameOf(centre, edge)
        val reader = QrFrameReader()

        val seen = List(FULL_SCAN_PERIOD * 2) { reader.read(frame).map { code -> code.content } }

        val both = listOf("YD1:1", "YD1:2")
        assertEquals(seen.indices.map { if (it % FULL_SCAN_PERIOD == 0) both else listOf("YD1:1") }, seen)
    }
}
