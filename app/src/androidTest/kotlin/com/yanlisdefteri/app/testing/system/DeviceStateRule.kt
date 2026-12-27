package com.yanlisdefteri.app.testing.system

import org.junit.rules.ExternalResource

/** Telefon ayarlarını değiştirir; kural olarak kullanılınca test bitince eski haline döner. */
class DeviceStateRule : ExternalResource() {
    private val restores = ArrayDeque<() -> Unit>()

    fun airplaneMode(on: Boolean) {
        val before = shell("cmd connectivity airplane-mode").trim() == "enabled"
        restores.addFirst { setAirplaneMode(before) }
        setAirplaneMode(on)
    }

    fun wifiAndData(on: Boolean) {
        val wifi = shell("settings get global wifi_on").trim() != "0"
        val data = shell("settings get global mobile_data").trim() != "0"
        restores.addFirst {
            setService("wifi", wifi)
            setService("data", data)
        }
        setService("wifi", on)
        setService("data", on)
    }

    fun rotateLeft() {
        val auto = shell("settings get system accelerometer_rotation").trim()
        val rotation = shell("settings get system user_rotation").trim()
        restores.addFirst {
            device.setOrientationNatural()
            restoreSetting("user_rotation", rotation)
            restoreSetting("accelerometer_rotation", auto)
        }
        device.setOrientationLeft()
        device.waitForIdle()
    }

    fun darkMode(on: Boolean) {
        val before = shell("cmd uimode night").substringAfter(':').trim()
        restores.addFirst { shell("cmd uimode night $before") }
        shell("cmd uimode night ${if (on) "yes" else "no"}")
        device.waitForIdle()
    }

    fun fontScale(scale: Float = 2.0f) {
        val before = shell("settings get system font_scale").trim()
        // Hiç yazılmamış ölçek "null" okunur; silmek yerine varsayılan 1.0 yazılır.
        restores.addFirst { restoreSetting("font_scale", if (before == "null") "1.0" else before) }
        shell("settings put system font_scale $scale")
        device.waitForIdle()
    }

    // Biri hata verse de kalan ayarlar geri yüklenir.
    override fun after() {
        val restore = restores.removeFirstOrNull() ?: return
        try {
            restore()
        } finally {
            after()
        }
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
