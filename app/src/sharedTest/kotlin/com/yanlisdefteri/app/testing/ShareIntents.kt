package com.yanlisdefteri.app.testing

import android.content.Intent
import android.net.Uri

/** Başka uygulamanın "Paylaş" niyeti. */
fun shareIntent(
    type: String,
    uris: List<Uri>,
): Intent {
    val intent =
        if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.single())
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
    return intent.setType(type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
