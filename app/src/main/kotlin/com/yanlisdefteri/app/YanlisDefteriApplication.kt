package com.yanlisdefteri.app

import android.app.Application

class YanlisDefteriApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
