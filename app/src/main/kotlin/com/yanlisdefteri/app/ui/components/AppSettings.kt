package com.yanlisdefteri.app.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/** Kalıcı reddedilen izin yalnız telefonun uygulama ayarından açılır. */
internal fun openAppSettings(context: Context) {
    val address = Uri.fromParts("package", context.packageName, null)
    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, address).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

internal fun openNotificationSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )
}
