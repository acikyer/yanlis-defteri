package com.yanlisdefteri.app.testing

import kotlinx.coroutines.CoroutineDispatcher
import kotlin.coroutines.CoroutineContext

/** İşleri test elle yürütene kadar bekletir. */
class QueueDispatcher : CoroutineDispatcher() {
    private val queue = ArrayDeque<Runnable>()

    val pending: Int get() = synchronized(queue) { queue.size }

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) {
        synchronized(queue) { queue.addLast(block) }
    }

    fun runAll() {
        while (true) {
            val next = synchronized(queue) { queue.removeFirstOrNull() } ?: return
            next.run()
        }
    }
}
