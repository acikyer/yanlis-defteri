package com.yanlisdefteri.app.ui.settings

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Yazmaları, [scope] çok iş parçacıklı olsa da veriliş sırasıyla tek tek yürütür. */
class WriteQueue(
    private val scope: CoroutineScope,
) {
    private var last: Job? = null

    @Synchronized
    fun submit(write: suspend () -> Unit): Job {
        val previous = last
        return scope
            .launch {
                previous?.join()
                write()
            }.also { last = it }
    }
}
