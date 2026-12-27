package com.yanlisdefteri.app.e2e // kural-muaf(KT_EMPTY_TEST): assert AppE2eTest.probe içindedir

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import org.junit.Test
import org.junit.runner.RunWith

/** Ayarlar ve karne ekranlarında hiçbir şey yapmayan düğme kalmaz. */
@RunWith(AndroidJUnit4::class)
@Seeded(Seed.EMPTY)
class SettingsDeadButtonE2eTest : SettingsScreensBase() {
    @Test
    fun everySettingsButtonDoesSomething() =
        probe(
            allowed = mapOf("Telefona uy" to "Seçili seçeneğe yeniden basmak bir şey değiştirmez"),
            open = ::openFullSettings,
        )

    @Test
    fun everyReportListButtonDoesSomething() = probe(emptyMap(), ::openReports)

    @Test
    fun everyReportButtonDoesSomething() = probe(emptyMap(), ::openReport)
}
