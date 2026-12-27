package com.yanlisdefteri.app.flow

import android.Manifest
import android.content.ContentResolver
import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.YanlisDefteriApplication
import java.io.File

/** Cihaz tarafı: WorkManager ve OpenCV uygulamanın kendisininki; fotoğraf galeriden paylaşılır. */
internal object FlowDevice {
    private val inserted = mutableListOf<Pair<ContentResolver, Uri>>()

    fun prepare(
        application: YanlisDefteriApplication,
        allowNotifications: Boolean,
    ) {
        if (allowNotifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry
                .getInstrumentation()
                .uiAutomation
                .grantRuntimePermission(application.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Kendi sağlayıcımızdaki adres paylaşımda reddedilir; MediaStore adresi yabancıdır.
    fun share(
        application: YanlisDefteriApplication,
        file: File,
    ): Uri {
        val values =
            ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            }
        val resolver = application.contentResolver
        val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
        inserted += resolver to uri
        checkNotNull(resolver.openOutputStream(uri)).use { out -> file.inputStream().use { it.copyTo(out) } }
        return uri
    }

    // Gerçek WorkManager ağ kısıtını kendisi izler.
    @Suppress("UnusedParameter")
    fun meetConstraints(application: YanlisDefteriApplication) = Unit

    fun release() {
        inserted.forEach { (resolver, uri) -> resolver.delete(uri, null, null) }
        inserted.clear()
    }
}
