package com.yanlisdefteri.app.ui.system

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.yanlisdefteri.app.R

internal fun Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

internal fun appSettingsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))

internal fun showLongToast(
    context: Context,
    message: CharSequence,
) {
    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
}

/** Sistem penceresini açacak uygulama yoksa bunu kullanıcıya söyler. */
internal fun launchOrExplain(
    context: Context,
    launch: () -> Unit,
) {
    try {
        launch()
    } catch (_: ActivityNotFoundException) {
        showLongToast(context, context.getString(R.string.gallery_no_app))
    }
}
