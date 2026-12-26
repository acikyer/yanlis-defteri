package com.yanlisdefteri.app.ui.paper

import com.yanlisdefteri.app.paper.PaperPdf

sealed interface PreviewContent {
    data object Making : PreviewContent

    data object Empty : PreviewContent

    data object Failed : PreviewContent

    data class Ready(
        val pdf: PaperPdf,
        /** Her üretimde artar; aynı dosya yolundaki eski sayfa görüntüsü kullanılmaz. */
        val generation: Int,
        val lowQualityCount: Int,
    ) : PreviewContent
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

    data object PermissionDenied : PreviewMessage
}

data class PreviewState(
    val content: PreviewContent = PreviewContent.Making,
    val saving: Boolean = false,
    val message: PreviewMessage? = null,
    val grey: Boolean = false,
)
