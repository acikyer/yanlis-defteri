package com.yanlisdefteri.app.ui.queue

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import com.yanlisdefteri.app.ui.system.hasPermission

private const val PREFERENCES = "notification_permission"
private const val KEY_ASKED = "asked"

interface NotificationPermission {
    /** İzin penceresi daha önce hiç açılmadıysa ve izin gerekiyorsa true. */
    fun shouldRequest(): Boolean

    fun markRequested()

    fun isEnabled(): Boolean
}

class AndroidNotificationPermission(
    context: Context,
) : NotificationPermission {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    override fun shouldRequest(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !preferences.getBoolean(KEY_ASKED, false) &&
            !appContext.hasPermission(Manifest.permission.POST_NOTIFICATIONS)

    override fun markRequested() {
        preferences.edit { putBoolean(KEY_ASKED, true) }
    }

    override fun isEnabled(): Boolean = NotificationManagerCompat.from(appContext).areNotificationsEnabled()
}
