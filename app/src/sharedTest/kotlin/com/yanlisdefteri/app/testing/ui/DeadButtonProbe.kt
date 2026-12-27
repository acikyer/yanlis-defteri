package com.yanlisdefteri.app.testing.ui

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.junit4.ComposeTestRule
import com.yanlisdefteri.app.testing.catalog.LabelTemplate

/** [open] ekranı her seferinde baştan kurar; [allowed] etiket kalıbı -> sessiz kalabilme nedenidir. */
class DeadButtonProbe(
    private val rule: ComposeTestRule,
    private val open: () -> Unit,
    private val allowed: Map<String, String> = emptyMap(),
    values: Map<String, Set<String>> = emptyMap(),
    private val allowEmpty: Boolean = false,
    private val waitMillis: Long = 2_000,
) {
    private class Target(
        val spot: Spot,
        val ordinal: Int,
    ) {
        val name = spot.place.name
    }

    /** Her basışta örtü kararının dayandığı veriler; beklenmeyen sonucu açıklamak içindir. */
    val pressLog = mutableListOf<String>()

    private val templates = allowed.keys.map { LabelTemplate(it, values) }

    init {
        require(allowed.values.none { it.isBlank() }) { "İzin verilen her sessiz düğme için neden yazılmalı" }
        val unbound = templates.filter { it.unboundPlaceholders.isNotEmpty() }.map { it.template }
        require(unbound.isEmpty()) { "İzin kalıbındaki yer tutuculara değer verilmeli: $unbound" }
    }

    /** Basılan düğmelerin adlarını döner; sessiz olanların hepsini tek hatada bildirir. */
    fun probe(): List<String> {
        open()
        val candidates = candidates()
        requireUsable(candidates)
        val targets = candidates.filterNot { target -> templates.any { it.matches(target.name) } }
        val problems =
            ScreenState(rule).use { state ->
                val watcher = ScreenWatcher(rule, state, waitMillis)
                targets.mapNotNull { problemWith(it, watcher, state) }
            }
        if (problems.isNotEmpty()) {
            throw AssertionError("${problems.size} sessiz düğme:\n" + problems.joinToString("\n"))
        }
        return targets.map { it.name }
    }

    private fun requireUsable(candidates: List<Target>) {
        val unused = templates.filter { template -> candidates.none { template.matches(it.name) } }.map { it.template }
        val fault =
            when {
                candidates.isEmpty() && !allowEmpty -> "Basılacak düğme yok: ekran boş ya da hâlâ yükleniyor"
                unused.isNotEmpty() -> "Hiçbir düğmeye uymayan izin kalıbı: $unused"
                else -> return
            }
        throw AssertionError(fault)
    }

    // Gezinti sırasında yeniden kurulan düğme yersiz görünebilir; ekran baştan açılıp yeniden gezilir.
    private fun spots(): Collection<Spot> {
        var lost = emptyList<String>()
        repeat(ATTEMPTS) { attempt ->
            if (attempt > 0) open()
            val found = linkedMapOf<Int, Spot>()
            lost =
                ScreenWalker(rule).walkSpots { spots ->
                    spots.forEach { found.putIfAbsent(it.index, it) }
                    false
                }
            if (lost.isEmpty()) return found.values
        }
        throw AssertionError("Yeri bulunamayan, basılamayan öğe: $lost")
    }

    private fun candidates(): List<Target> {
        val counts = mutableMapOf<String, Int>()
        return spots().mapNotNull { spot ->
            val ordinal = counts.merge(spot.place.name, 1, Int::plus) ?: 1
            val node = spot.node
            Target(spot, ordinal).takeIf { (node.isClickable || node.isAdjustable) && node.isEnabled }
        }
    }

    // Önce bütün göründüğü adımda durulur; hiç görünmüyorsa (boyutu sıfır, ekran dışı) son görülen döner.
    private fun find(target: Target): SemanticsNode? {
        var last: SemanticsNode? = null

        fun walkUntil(enough: (SemanticsNode) -> Boolean): SemanticsNode? {
            var result: SemanticsNode? = null
            ScreenWalker(rule).walkSpots { spots ->
                val match = spots.firstOrNull { it.place.isAt(target.spot.place) }?.node
                if (match != null) last = match
                result = match?.takeIf(enough)
                result != null
            }
            return result
        }
        return walkUntil { it.isShown() } ?: walkUntil { !it.boundsInRoot.isEmpty } ?: last
    }

    private fun fetch(id: Int): SemanticsNode? =
        rule.onAllNodes(hasId(id)).fetchSemanticsNodes(atLeastOneRootRequired = false).firstOrNull()

    private fun problemWith(
        target: Target,
        watcher: ScreenWatcher,
        state: ScreenState,
    ): String? {
        val press = PressTrial(rule, watcher, target.name, pressLog::add) { reopen(target, state) }
        var fault: String? = null
        var point = 0
        do {
            var trial = press.run(point, wholeWindow = false)
            // İlk değişiklik arka planınkiyse asıl tepki sonra gelebilir.
            if (trial.explained) trial = press.run(point, wholeWindow = true)
            if (trial.fault == null) return null
            fault = if (trial.silent) fault ?: trial.fault else trial.fault
            point++
        } while (trial.silent && point < trial.points)
        return "- '${target.name}' (${target.ordinal}.): $fault"
    }

    // Düğme kaydırılırken ya da parmak izi alınırken yeniden kurulabilir; görünür ve aynı adlı kalmazsa ekran baştan açılır.
    private fun reopen(
        target: Target,
        state: ScreenState,
    ): Opened? {
        var opened: Opened? = null
        var left = ATTEMPTS
        while (left-- > 0 && opened?.visible != true) {
            if (left < ATTEMPTS - 1) pressLog += "'${target.name}' kaybolduğu için ekran yeniden açıldı"
            opened =
                openAt(target)?.let {
                    val screen = state.snapshot()
                    // Sınır ana iş parçacığında bir kez okunur; yerleşim sürerken okunan sınır boş görünebilir.
                    Opened(it, screen, visible = rule.runOnIdle { !it.boundsInRoot.isEmpty })
                }
        }
        return opened
    }

    private fun openAt(target: Target): SemanticsNode? {
        open()
        val found = find(target) ?: return null
        if (!found.isShown()) bringIntoView(found.id)
        return fetch(found.id)?.takeIf { it.displayName == target.name }
    }

    // Kaydırma düğümü yeniden kurdurursa performScrollTo hata verir; sonraki açılışta yeniden aranır.
    private fun bringIntoView(id: Int) {
        try {
            rule.scrollIntoView(id)
        } catch (gone: AssertionError) {
            if (fetch(id) != null) throw gone
            pressLog += "kaydırırken düğüm yok oldu: ${gone.message}"
        }
        rule.waitForIdle()
    }

    private companion object {
        const val ATTEMPTS = 3
    }
}
