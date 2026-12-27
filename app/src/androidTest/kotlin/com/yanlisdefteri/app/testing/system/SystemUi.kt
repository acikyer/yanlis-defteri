package com.yanlisdefteri.app.testing.system

import android.os.SystemClock
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

private const val TIMEOUT = 5_000L
private const val POLL = 200L

private fun tap(
    selector: BySelector,
    what: String,
) {
    val found = checkNotNull(device.wait(Until.findObject(selector), TIMEOUT)) { "$what ekranda bulunamadı" }
    found.click()
    device.waitForIdle()
}

/** Android izin penceresi. */
object PermissionDialog {
    private fun button(vararg ids: String) = By.res(Pattern.compile(".*:id/(${ids.joinToString("|")})"))

    private val allow = button("permission_allow_button", "permission_allow_foreground_only_button")
    private val deny = button("permission_deny_button", "permission_deny_and_dont_ask_again_button")

    fun isShown(): Boolean = device.wait(Until.hasObject(allow), TIMEOUT)

    fun canBeDenied(): Boolean = device.hasObject(deny)

    fun grant() = tap(allow, "İzin ver düğmesi")

    fun deny() = tap(deny, "Reddet düğmesi")
}

/** Sistemin paylaşma penceresi. */
object ShareSheet {
    // Sistem hata penceresi de "android" paketindendir; öndeki etkinliğin paylaşma ekranı olduğu aranır.
    private val chooserInFront = Regex("ResumedActivity.*ChooserActivity")

    fun isShown(): Boolean = awaitInFront(true)

    /** Beklemeden bakar; Compose saatini ilerleten bir bekleyişin içinde kullanılır. */
    fun isInFront(): Boolean = chooserInFront.containsMatchIn(shell("dumpsys activity activities"))

    fun dismiss() {
        // pressBack'in dönüşü yalnız erişilebilirlik olayına bakar; yavaş telefonda pencere kapansa da false olabilir.
        device.pressBack()
        check(awaitInFront(false)) { "Paylaşma penceresi kapatılamadı" }
    }

    private fun awaitInFront(expected: Boolean): Boolean {
        val deadline = SystemClock.uptimeMillis() + TIMEOUT
        while (isInFront() != expected) {
            if (SystemClock.uptimeMillis() >= deadline) return false
            SystemClock.sleep(POLL)
        }
        device.waitForIdle()
        return true
    }
}

object NotificationShade {
    private const val PACKAGE = "com.android.systemui"

    private fun notification(title: String) = By.pkg(PACKAGE).textContains(title)

    fun open() {
        check(device.openNotification()) { "Bildirim gölgesi açılamadı" }
        check(device.wait(Until.hasObject(By.pkg(PACKAGE)), TIMEOUT)) { "Bildirim gölgesi görünmedi" }
        device.waitForIdle()
    }

    fun has(title: String): Boolean = device.wait(Until.hasObject(notification(title)), TIMEOUT)

    fun tap(title: String) = tap(notification(title), "'$title' bildirimi")

    /** Gölge açıkken "Tümünü temizle"ye basar; düğme yoksa (gölge kapalı ya da bildirim yok) hata verir. */
    fun clear() = tap(By.res(PACKAGE, "dismiss_text"), "Tümünü temizle düğmesi")

    fun close() {
        shell("cmd statusbar collapse")
        device.waitForIdle()
    }
}
