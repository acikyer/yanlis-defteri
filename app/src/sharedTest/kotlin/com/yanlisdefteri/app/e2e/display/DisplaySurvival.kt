package com.yanlisdefteri.app.e2e.display

import android.content.res.Configuration
import org.junit.Assert.assertEquals

private data class ScreenSetting(
    val orientation: Int,
    val night: Int,
    val fontScale: Float,
)

private fun Configuration.setting() = ScreenSetting(orientation, uiMode and Configuration.UI_MODE_NIGHT_MASK, fontScale)

private fun ScreenSetting.after(change: DisplayChange) =
    when (change) {
        DisplayChange.LANDSCAPE -> copy(orientation = Configuration.ORIENTATION_LANDSCAPE)
        DisplayChange.DARK_THEME -> copy(night = Configuration.UI_MODE_NIGHT_YES)
        DisplayChange.LARGE_FONT -> copy(fontScale = 2.0f)
    }

/** Her ekran halini uygulayıp geri alır; değişikliğin etkinliğe ulaştığı ve girdinin kaldığı her adımda denetlenir. */
internal fun DisplayChanger.assertSurvives(
    recreate: () -> Unit,
    configuration: () -> Configuration,
    assertKept: () -> Unit,
) {
    assertKept()
    DisplayChange.entries.forEach { change ->
        val before = configuration().setting()
        apply(change)
        recreate()
        assertEquals("$change etkinliğe uygulanmadı", before.after(change), configuration().setting())
        kept("$change uygulanınca", assertKept)
        revert(change)
        recreate()
        assertEquals("$change geri alınmadı", before, configuration().setting())
        kept("$change geri alınınca", assertKept)
    }
}

private fun kept(
    step: String,
    assertKept: () -> Unit,
) {
    runCatching(assertKept).onFailure { throw AssertionError("$step girdi kayboldu: ${it.message}", it) }
}
