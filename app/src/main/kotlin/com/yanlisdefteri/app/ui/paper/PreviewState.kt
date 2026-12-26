package com.yanlisdefteri.app.ui.paper

import com.yanlisdefteri.app.paper.PaperPdf

sealed interface PreviewContent {
    data object Making : PreviewContent

    data object Empty : PreviewContent

    data class Failed(
        val broken: BrokenImage? = null,
    ) : PreviewContent

    data class Ready(
        val pdf: PaperPdf,
        /** Her üretimde artar; aynı dosya yolundaki eski sayfa görüntüsü kullanılmaz. */
        val generation: Int,
        val lowQualityCount: Int,
    ) : PreviewContent
}

/** Kâğıdın üretilemesine yol açan okunamayan görsel. */
sealed interface BrokenImage {
    data object Logo : BrokenImage

    data class Question(
        val number: Int,
        val topic: String,
    ) : BrokenImage
}

enum class SaveKind { PDF, IMAGES }

sealed interface PreviewMessage {
    data class Saved(
        val location: String,
        val count: Int,
        val kind: SaveKind,
    ) : PreviewMessage

    data object SaveFailed : PreviewMessage

    data object ShareFailed : PreviewMessage

    /** [blocked] ise sistem artık sormaz; izin yalnız uygulama ayarından açılır. */
    data class PermissionDenied(
        /** İzin verilince yapılacak kayıt. */
        val kind: SaveKind,
        val blocked: Boolean,
    ) : PreviewMessage
}

data class PreviewState(
    val content: PreviewContent = PreviewContent.Making,
    val saving: Boolean = false,
    val message: PreviewMessage? = null,
    val grey: Boolean = false,
)
