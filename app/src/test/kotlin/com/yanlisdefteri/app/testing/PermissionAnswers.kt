package com.yanlisdefteri.app.testing

import android.Manifest
import android.app.Activity
import android.app.Application
import android.app.NotificationManager
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.robolectric.Shadows.shadowOf
import org.robolectric.util.ReflectionHelpers

/** Sistem izin penceresine verilen yanıtlar; Robolectric'te pencere olmadığı için sonuç elle iletilir. */
object PermissionAnswers {
    private val application: Application = ApplicationProvider.getApplicationContext()

    fun allowNotifications() {
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    fun isAsked(onActivity: ((Activity) -> Unit) -> Unit): Boolean {
        var asked = false
        onActivity { asked = shadowOf(it).lastRequestedPermission != null }
        return asked
    }

    /** [canAskAgain] yanlışsa sistem bir daha sormaz. */
    fun deny(
        onActivity: ((Activity) -> Unit) -> Unit,
        canAskAgain: Boolean,
    ) {
        onActivity { activity ->
            val request = checkNotNull(shadowOf(activity).lastRequestedPermission) { "İzin istenmedi" }
            val permissions = request.requestedPermissions
            permissions.forEach {
                shadowOf(application.packageManager).setShouldShowRequestPermissionRationale(it, canAskAgain)
            }
            val denied = IntArray(permissions.size) { PackageManager.PERMISSION_DENIED }
            // Sonuç elle iletilince "istek sürüyor" bayrağı kalır ve sonraki istek boş yanıtla düşer.
            ReflectionHelpers.setField(Activity::class.java, activity, "mHasCurrentPermissionsRequest", false)
            // Telefonda ret bildirimleri de kapatır; gölge bunu kendisi yapmaz.
            if (Manifest.permission.POST_NOTIFICATIONS in permissions) {
                shadowOf(application.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
            }
            activity.onRequestPermissionsResult(request.requestCode, permissions, denied)
        }
    }
}
