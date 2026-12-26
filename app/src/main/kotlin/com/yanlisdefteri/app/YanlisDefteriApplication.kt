package com.yanlisdefteri.app

import android.app.Application
import androidx.work.Configuration
import androidx.work.DelegatingWorkerFactory

class YanlisDefteriApplication :
    Application(),
    Configuration.Provider {
    val container: AppContainer by lazy { AppContainer(this) }

    /** İşçi fabrikaları, bağımlılıkları hazır olunca onCreate içinde buraya eklenir. */
    val workerFactory = DelegatingWorkerFactory()

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()
}
