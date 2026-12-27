package com.yanlisdefteri.app.testing.system

import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource

private const val READ_FONT_SCALE = "settings get system font_scale"
private const val FONT_TIMEOUT_MS = 10_000L
private const val FONT_SETTLE_MS = 500L
private const val FONT_POLL_MS = 50L

private enum class Setting { AIRPLANE, WIFI_DATA, ROTATION, DARK_MODE, FONT_SCALE }

// Sistem uygulanan yapılandırmayı ayara gecikmeli geri yazdığı için hemen ardından gelen yazma kaybolabilir.
private fun writeFontScale(value: String) {
    val target = value.toFloat()
    val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
    val command = "settings put system font_scale $value"
    val deadline = SystemClock.uptimeMillis() + FONT_TIMEOUT_MS
    var settledSince: Long? = null
    shell(command)
    while (true) {
        val stored = shell(READ_FONT_SCALE).trim().toFloatOrNull()
        val applied = resources.configuration.fontScale
        val now = SystemClock.uptimeMillis()
        settledSince = if (stored == target && applied == target) settledSince ?: now else null
        if (settledSince != null && now - settledSince >= FONT_SETTLE_MS) break
        check(now < deadline) { "Yazı ölçeği $value olarak uygulanamadı (ayar: $stored, uygulama: $applied)" }
        if (stored != target) shell(command)
        SystemClock.sleep(FONT_POLL_MS)
    }
    device.waitForIdle()
}

/** Telefon ayarlarını değiştirir; kural olarak kullanılınca test bitince eski haline döner. */
class DeviceStateRule : ExternalResource() {
    private val restores = LinkedHashMap<Setting, () -> Unit>()

    fun airplaneMode(on: Boolean) {
        val before = shell("cmd connectivity airplane-mode").trim() == "enabled"
        restoreOnce(Setting.AIRPLANE) { setAirplaneMode(before) }
        setAirplaneMode(on)
    }

    fun wifiAndData(on: Boolean) {
        val wifi = shell("settings get global wifi_on").trim() != "0"
        val data = shell("settings get global mobile_data").trim() != "0"
        restoreOnce(Setting.WIFI_DATA) {
            setService("wifi", wifi)
            setService("data", data)
        }
        setService("wifi", on)
        setService("data", on)
    }

    fun rotateLeft() {
        val auto = shell("settings get system accelerometer_rotation").trim()
        val rotation = shell("settings get system user_rotation").trim()
        restoreOnce(Setting.ROTATION) {
            device.setOrientationNatural()
            restoreSetting("user_rotation", rotation)
            restoreSetting("accelerometer_rotation", auto)
        }
        device.setOrientationLeft()
        device.waitForIdle()
    }

    fun darkMode(on: Boolean) {
        val before = shell("cmd uimode night").substringAfter(':').trim()
        restoreOnce(Setting.DARK_MODE) { shell("cmd uimode night $before") }
        shell("cmd uimode night ${if (on) "yes" else "no"}")
        device.waitForIdle()
    }

    fun fontScale(scale: Float = 2.0f) {
        val before = shell(READ_FONT_SCALE).trim()
        // Hiç yazılmamış ölçek "null" okunur; silmek yerine varsayılan 1.0 yazılır.
        restoreOnce(Setting.FONT_SCALE) { writeFontScale(if (before == "null") "1.0" else before) }
        writeFontScale(scale.toString())
    }

    // Biri hata verse de kalan ayarlar geri yüklenir.
    override fun after() {
        val restore = restores.keys.lastOrNull()?.let(restores::remove) ?: return
        try {
            restore()
        } finally {
            after()
        }
    }

    // Aynı ayarın sonraki değişiklikleri ilk kaydedilen asıl değeri ezmez.
    private fun restoreOnce(
        setting: Setting,
        restore: () -> Unit,
    ) {
        if (setting !in restores) restores[setting] = restore
    }

    private fun restoreSetting(
        name: String,
        value: String,
    ) {
        shell("settings " + if (value == "null") "delete system $name" else "put system $name $value")
    }

    private fun setAirplaneMode(on: Boolean) {
        shell("cmd connectivity airplane-mode ${if (on) "enable" else "disable"}")
    }

    private fun setService(
        name: String,
        on: Boolean,
    ) {
        shell("svc $name ${if (on) "enable" else "disable"}")
    }
}
