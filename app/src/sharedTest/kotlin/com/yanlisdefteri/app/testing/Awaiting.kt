package com.yanlisdefteri.app.testing

import androidx.compose.ui.test.junit4.ComposeContentTestRule

/** Arka planda yüklenen görseller ekrana gelmeden görüntü alınmasın. */
fun ComposeContentTestRule.awaiting(condition: () -> Boolean): () -> Unit = { waitUntil(timeoutMillis = 10_000, condition) }
