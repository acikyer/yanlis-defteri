package com.yanlisdefteri.app.e2e.review // kural-muaf(KT_EMPTY_TEST): assert AppE2eTest.probe içindedir

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.samples.SampleEntry
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

private const val SELECTED = "Zaten seçili olan seçili kalır"

// Yüklenmiş görselde çerçeve ve görsel ayrı düğümdür.
private const val NODES_PER_IMAGE = 2

/** Her basışta veri ve yarım deneme sıfırlanır. */
@RunWith(AndroidJUnit4::class)
class ReviewDeadButtonE2eTest : ReviewE2eTest() {
    private fun endExam() {
        val exam = activeExam() ?: return
        runBlocking {
            app.data.exams.stop(exam.exam.id)
            app.data.exams.finish(exam.exam.id)
        }
    }

    // Satır görselleri adsızdır ve sonradan gelir; gelmeden yoklanırsa ekran durağan sayılmaz.
    private fun waitRowImages(count: Int) {
        val image =
            SemanticsMatcher("satır görseli") {
                val bounds = it.boundsInRoot
                with(it.layoutInfo.density) {
                    bounds.width.toInt() == 44.dp.roundToPx() && bounds.height.toInt() == 50.dp.roundToPx()
                }
            }
        waitUntil { compose.onAllNodes(image, useUnmergedTree = false).fetchSemanticsNodes().size == count * NODES_PER_IMAGE }
    }

    private fun cards(back: Boolean): () -> Unit {
        val samples = dueSamples(1, 1)
        return {
            resetData(samples)
            addSolution(samples.first())
            openCards()
            waitDescription("Soru görseli")
            if (back) {
                click("Çözüm fotoğrafı")
                waitDescription("Çözüm görseli")
            }
        }
    }

    // Deneme soruları karışık gelir; satırlar aynı görünsün diye tek konu kullanılır.
    private fun sameTopic(): List<SampleEntry> {
        val base = dueSamples(0).single()
        return List(3) { base.copy(id = it + 1) }
    }

    private fun exam(then: () -> Unit): () -> Unit {
        val samples = sameTopic()
        return {
            resetData(samples)
            // Etkinlik kapandıktan sonra bitirilir; açık ekran bitişe tepki vermesin.
            endExam()
            launchHome()
            click("Süreli deneme")
            waitText("Defterde 3 var")
            then()
        }
    }

    @Test
    fun cardFront() = probe(emptyMap(), cards(back = false))

    @Test
    fun cardBack() = probe(emptyMap(), cards(back = true))

    @Test
    fun examSetup() = probe(mapOf("Matematik" to SELECTED), exam {})

    @Test
    fun examSolving() =
        probe(
            mapOf("2. soru" to SELECTED),
            exam {
                click("Denemeyi başlat")
                click("Sonraki soru")
                waitDescription("2. sorunun fotoğrafı")
            },
        )

    @Test
    fun examMarking() =
        probe(
            emptyMap(),
            exam {
                click("Denemeyi başlat")
                click("Bitir")
                click("Denemeyi bitir")
                waitText("Sonucu kaydet")
                waitGone("Denemeyi bitir?")
                waitRowImages(3)
            },
        )
}
