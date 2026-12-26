package com.yanlisdefteri.core.model

enum class PageEdge(
    val code: String,
    val displayName: String,
) {
    LEFT("sol", "Sol"),
    TOP("ust", "Üst"),
    RIGHT("sag", "Sağ"),
    BOTTOM("alt", "Alt"),
}

/** [code] kayıtta saklanan kalıcı değerdir; [fromCode] ile geri okunur. */
sealed class RetakeReason(
    val code: String,
    val title: String,
    val description: String,
) {
    data class EdgeCut(
        val edge: PageEdge?,
    ) : RetakeReason(
            code = if (edge == null) EDGE_CODE else "$EDGE_CODE:${edge.code}",
            title = if (edge == null) "Soru kesik" else "${edge.displayName} kenar kesik",
            description =
                if (edge == null) {
                    "Sorunun bir kısmı kadraj dışında. Tamamı görünecek şekilde yeniden çek."
                } else {
                    "${edge.displayName} taraftaki kısım kadraj dışında. Tamamı görünecek şekilde yeniden çek."
                },
        )

    data object HandCovering : RetakeReason(
        "hand",
        "El kapatıyor",
        "El veya parmak sorunun üstünde. Elini çekip yeniden çek.",
    )

    data object Blurry : RetakeReason(
        "blur",
        "Fotoğraf bulanık",
        "Yazı okunmuyor. Telefonu sabit tutup yeniden çek.",
    )

    data object Glare : RetakeReason(
        "glare",
        "Parlama var",
        "Yazının üstünde parlama var. Açıyı değiştirip yeniden çek.",
    )

    data object LowResolution : RetakeReason(
        "low_resolution",
        "Çözünürlük çok düşük",
        "Basılınca okunmaz. Telefonu yaklaştırıp yeniden çek.",
    )

    data object NoQuestion : RetakeReason(
        "no_question",
        "Soru bulunamadı",
        "Fotoğrafta soru görünmüyor. Soruyu kadraja alıp yeniden çek.",
    )

    /** Yapay zekâ yeniden çekim isteyip nedeni bilinen sınıflardan vermediğinde kullanılır. */
    data object Unclear : RetakeReason(
        "unclear",
        "Fotoğraf yeterli değil",
        "Soru tam okunamıyor. Daha net ve tam görünecek şekilde yeniden çek.",
    )

    companion object {
        private const val EDGE_CODE = "edge"

        fun fromCode(code: String): RetakeReason? {
            if (code == EDGE_CODE || code.startsWith("$EDGE_CODE:")) {
                return EdgeCut(PageEdge.entries.firstOrNull { "$EDGE_CODE:${it.code}" == code })
            }
            return listOf(HandCovering, Blurry, Glare, LowResolution, NoQuestion, Unclear)
                .firstOrNull { it.code == code }
        }
    }
}
