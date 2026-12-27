package com.yanlisdefteri.app.testing.ui

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.junit4.ComposeTestRule

/** Baştan açılmış ekranda basılacak düğme ve ekranın o anki parmak izi; [visible] açılıştaki karardır, sonradan değişmez. */
internal class Opened(
    val node: SemanticsNode,
    val screen: Map<String, String>,
    val visible: Boolean,
)

/** Tek noktaya tek basışın sonucu; [silent] ise [points] içindeki sonraki nokta denenebilir. */
internal class Trial(
    val fault: String?,
    val silent: Boolean = false,
    val explained: Boolean = false,
    val points: Int = 1,
)

/** Bir düğmeyi bir noktadan dener; [reopen] ekranı baştan kurar, düğme yoksa null döner. */
internal class PressTrial(
    private val rule: ComposeTestRule,
    private val watcher: ScreenWatcher,
    private val name: String,
    private val log: (String) -> Unit,
    private val reopen: () -> Opened?,
) {
    private class Pressed(
        val screen: Map<String, String>,
        val restless: Set<String>,
        val reaction: ScreenWatcher.Reaction,
        val points: Int,
    )

    fun run(
        point: Int,
        wholeWindow: Boolean,
    ): Trial {
        val opened = reopen()
        val visible = opened?.takeIf { it.visible }
        val restless = visible?.let { watcher.restlessKeys() }
        return when {
            opened == null -> Trial("ekran yeniden açılınca bulunamadı")
            visible == null -> Trial("ekranda görünmüyor, basılamıyor")
            restless == null -> Trial("ekran durağan değil: dokunmadan öğe ekleniyor, siliniyor ya da pencere değişiyor")
            else -> press(visible, restless, point, wholeWindow)
        }
    }

    private fun press(
        opened: Opened,
        restless: Set<String>,
        point: Int,
        wholeWindow: Boolean,
    ): Trial {
        // İzleme süresinde yerleşim tamamlanmış olabilir; örtü kararı taze düğümle verilir.
        val interaction = rule.onNode(hasId(opened.node.id))
        val actions = pressActions(interaction, interaction.fetchSemanticsNode(), log)
        val action = actions.getOrNull(point)
        val reaction = action?.let { watcher.reactionTo(it, restless, wholeWindow) }
        val what = if (opened.node.isAdjustable) "değeri değiştirilince" else "basınca"
        return when {
            action == null -> Trial("üstü kapalı: başka dokunulabilir öğe örtüyor")
            reaction == null -> Trial("$what hiçbir şey değişmedi", silent = true, points = actions.size)
            else -> compareUntouched(Pressed(opened.screen, restless, reaction, actions.size))
        }
    }

    // Ekran yeniden açılıp en az aynı süre dokunmadan izlenir; arka plan değişikliği tepki sayılmasın.
    private fun compareUntouched(pressed: Pressed): Trial {
        val control = reopen()
        check(control != null && control.visible) { "'$name' denetim için yeniden bulunamadı" }
        return when {
            !opensAlike(pressed.screen, control.screen, pressed.restless) ->
                Trial("ekran durağan değil: yeniden açılan ekran basmadan önceki ekrandan farklı")
            watcher.appearsUntouched(pressed.reaction) ->
                Trial(
                    "basınca hiçbir şey değişmedi: aynı değişiklik dokunmadan da oluyor",
                    silent = true,
                    explained = true,
                    points = pressed.points,
                )
            else -> Trial(null)
        }
    }
}
