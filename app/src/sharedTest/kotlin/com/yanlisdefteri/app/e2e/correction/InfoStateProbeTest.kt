package com.yanlisdefteri.app.e2e.correction

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val CHOSEN = "Zaten seçili olanı yeniden seçmek bir şey değiştirmez"
private const val FOCUSED = "Ad yazıldıktan sonra alan zaten odakta, klavye açık; yeniden dokunmak bir şey değiştirmez"
private const val BEHIND = "Pencerenin arkasında kalır, dokunulamaz; pencere kapalıyken ayrıca taranır"

private val BOOK_PAGE =
    listOf(
        "Geri",
        "Matematik soru bankası, Son kullandığın",
        "Yeni nesil deneme, Matematik",
        "Işık fen soru bankası, Fen Bilimleri",
        "Yeni kitap ekle",
        "Test",
        "Soru no",
        "Tamam",
    )

@Suppress("TooManyFunctions") // Her test bir ekran durumudur.
@RunWith(AndroidJUnit4::class)
class InfoStateProbeTest {
    @get:Rule
    val compose = createComposeRule()

    private fun probe(
        screens: InfoScreens,
        allowed: List<String> = emptyList(),
        reason: String = CHOSEN,
    ) {
        DeadButtonProbe(compose, open = screens::open, allowed = allowed.associateWith { reason }).probe()
    }

    @Test
    fun rejectedSolution() = probe(compose.failedSolution())

    @Test
    fun failedSave() = probe(compose.failedSave())

    @Test
    fun failedLoad() = probe(compose.failedLoad())

    @Test
    fun missingQuestion() = probe(InfoScreens(compose, info = { null }))

    @Test
    fun lesson() = probe(compose.lessonPage(), listOf("Matematik", "Üçgenler", "Şekil", "Orta"))

    @Test
    fun lessonWithEveryTopic() = probe(compose.fullTopicList(), listOf("Matematik", "Üçgenler", "Şekil", "Orta"))

    @Test
    fun lessonWithoutSubject() = probe(compose.unchosenLesson())

    @Test
    fun book() = probe(compose.bookPage())

    @Test
    fun emptyBookDialog() = probe(compose.newBookDialog(), BOOK_PAGE, BEHIND)

    @Test
    fun filledBookDialog() {
        val behind = BOOK_PAGE.associateWith { BEHIND }
        val screens = compose.newBookDialog("Deneme seti")
        DeadButtonProbe(compose, open = screens::open, allowed = behind + ("Kitap adı" to FOCUSED)).probe()
    }
}
