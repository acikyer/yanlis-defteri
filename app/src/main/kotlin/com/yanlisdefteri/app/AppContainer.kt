package com.yanlisdefteri.app

import android.content.Context

/** Elle bağımlılık kurulumu; uygulama ömrü boyunca tek örnek. */
class AppContainer(
    context: Context,
) {
    val appContext: Context = context.applicationContext
}
