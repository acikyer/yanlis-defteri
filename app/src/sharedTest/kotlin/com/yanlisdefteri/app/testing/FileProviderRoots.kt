package com.yanlisdefteri.app.testing

import androidx.core.content.FileProvider

// FileProvider kök klasörleri süreç boyunca önbelleğe alır; Robolectric her teste ayrı klasör verir.
fun forgetFileProviderRoots() {
    val cache = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
    (cache.get(null) as MutableMap<*, *>).clear()
}
