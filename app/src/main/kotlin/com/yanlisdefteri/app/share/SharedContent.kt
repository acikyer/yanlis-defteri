package com.yanlisdefteri.app.share

import android.net.Uri

sealed interface SharedContent {
    data class Images(
        val uris: List<Uri>,
        val sourceName: String? = null,
    ) : SharedContent

    data class Pdf(
        val uri: Uri,
    ) : SharedContent
}
