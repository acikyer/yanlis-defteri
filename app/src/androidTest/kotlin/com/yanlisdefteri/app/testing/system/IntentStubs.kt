package com.yanlisdefteri.app.testing.system

import android.app.Activity
import android.app.Instrumentation
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.anyIntent
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.isInternal
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.anyOf
import org.hamcrest.Matchers.not

/** Sistem pencerelerinin sahteleri; testte `IntentsRule` kurulu olmalıdır. Kamera uygulama içidir. */
object IntentStubs {
    private const val SYSTEM_PHOTO_PICKER = "androidx.activity.result.contract.action.PICK_IMAGES"

    /** Uygulamadan çıkan her niyeti yutar; diğer sahtelerden önce çağrılır. */
    fun blockExternal() {
        intending(allOf(anyIntent(), not(isInternal()))).respondWith(cancelled())
    }

    fun photoPicker(uris: List<Uri>) {
        intending(anyOf(hasAction(MediaStore.ACTION_PICK_IMAGES), hasAction(SYSTEM_PHOTO_PICKER))).respondWith(picked(uris))
    }

    fun openDocument(uris: List<Uri>) {
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(picked(uris))
    }

    fun createDocument(uri: Uri) {
        intending(hasAction(Intent.ACTION_CREATE_DOCUMENT)).respondWith(picked(listOf(uri)))
    }

    /** Paylaşma penceresi ve doğrudan gönderim açılmaz; niyet `intended` ile denetlenir. */
    fun share() {
        intending(anyOf(hasAction(Intent.ACTION_CHOOSER), hasAction(Intent.ACTION_SEND))).respondWith(cancelled())
    }

    private fun cancelled() = Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)

    private fun picked(uris: List<Uri>): Instrumentation.ActivityResult {
        if (uris.isEmpty()) return cancelled()
        val intent = Intent().addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        intent.data = uris.first()
        val clip = ClipData.newRawUri("", uris.first())
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        intent.clipData = clip
        return Instrumentation.ActivityResult(Activity.RESULT_OK, intent)
    }
}
