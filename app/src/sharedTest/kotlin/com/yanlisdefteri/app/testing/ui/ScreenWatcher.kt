package com.yanlisdefteri.app.testing.ui

import androidx.compose.ui.test.junit4.ComposeTestRule

/** Ekranı belirli bir süre boyunca izler; süre [waitMillis] ile ölçülür. */
internal class ScreenWatcher(
    private val rule: ComposeTestRule,
    private val state: ScreenState,
    private val waitMillis: Long,
) {
    /** Basınca görülen değişiklik ve görülene kadar geçen süre. */
    class Reaction(
        val change: Map<String, Int>,
        val elapsed: Long,
    )

    /** Dokunmadan kendiliğinden değişen öğeler; ekranın yapısı da değişiyorsa null. */
    fun restlessKeys(): Set<String>? {
        val first = state.snapshot()
        val restless = mutableSetOf<String>()
        val unstable =
            watch(waitMillis) {
                val now = state.snapshot()
                restless += now.keys.filter { now[it] != first[it] }
                now.keys != first.keys || restless.any { !it.startsWith(NODE) }
            }
        return restless.takeIf { unstable == null }
    }

    fun reactionTo(
        action: () -> Unit,
        ignored: Set<String>,
    ): Reaction? {
        val before = state.snapshot()
        action()
        var change = emptyMap<String, Int>()
        val elapsed =
            watch(waitMillis) {
                change = changes(before, state.snapshot(), ignored)
                change.isNotEmpty()
            }
        return elapsed?.let { Reaction(change, it) }
    }

    /** Ekran az önce yeniden açılmışken çağrılır: aynı değişiklik basmadan da oluyor mu? */
    fun appearsUntouched(reaction: Reaction): Boolean {
        val before = state.snapshot()
        // Basılan koşudaki ön izleme ve tepki süresi kadar, biraz da payla.
        val duration = waitMillis + reaction.elapsed + MARGIN
        return watch(duration) { changes(before, state.snapshot()).covers(reaction.change) } != null
    }

    /** [done] sağlanırsa geçen süreyi, [duration] hem sanal hem gerçek saatte dolarsa null döner. */
    private fun watch(
        duration: Long,
        done: () -> Boolean,
    ): Long? {
        val start = System.nanoTime()
        var advanced = 0L
        while (true) {
            rule.waitForIdle()
            val real = (System.nanoTime() - start) / NANOS_PER_MILLI
            if (done()) return maxOf(advanced, real)
            if (advanced >= duration && real >= duration) return null
            // İki gözlem aynı sanal ve gerçek süreyi kapsasın diye saat burada ilerletilir.
            if (advanced < duration) {
                rule.mainClock.advanceTimeBy(CLOCK_STEP)
                advanced += CLOCK_STEP
            }
            Thread.sleep(PAUSE)
        }
    }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000
        const val CLOCK_STEP = 100L
        const val PAUSE = 10L
        const val MARGIN = 500L
    }
}
