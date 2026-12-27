package com.yanlisdefteri.app.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityOptionsCompat
import androidx.core.net.toUri
import com.yanlisdefteri.app.testing.fakeUri

class Launch(
    val contract: ActivityResultContract<*, *>,
    val input: Any?,
)

/** Sistem pencerelerinin ve izinlerin yerine geçer; her açılışı kaydeder. */
class SystemSpy :
    ActivityResultRegistry(),
    ActivityResultRegistryOwner {
    override val activityResultRegistry: ActivityResultRegistry = this

    val granted = mutableSetOf<String>()
    val launches = mutableListOf<Launch>()
    val started = mutableListOf<Intent>()

    /** Açıkken izin istekleri hemen reddedilir; kapalıyken pencere açık kalmış sayılır. */
    var denyPermissions = false
    var pickedPhotos: List<Uri> = listOf(fakeUri(40), fakeUri(41))
    var onPermissionLaunch: () -> Unit = {}
    var onEvent: (String) -> Unit = {}

    override fun <I, O> onLaunch(
        requestCode: Int,
        contract: ActivityResultContract<I, O>,
        input: I,
        options: ActivityOptionsCompat?,
    ) {
        launches += Launch(contract, input)
        onEvent("sistem penceresi ${launches.size}")
        answerFor(contract, input)?.let { dispatchResult(requestCode, it) }
    }

    private fun answerFor(
        contract: ActivityResultContract<*, *>,
        input: Any?,
    ): Any? =
        when (contract) {
            is ActivityResultContracts.PickMultipleVisualMedia -> pickedPhotos
            is ActivityResultContracts.OpenDocument -> "content://test/yeni.pdf".toUri()
            is ActivityResultContracts.RequestPermission -> permissionAnswer(false)
            is ActivityResultContracts.RequestMultiplePermissions ->
                permissionAnswer((input as Array<*>).associate { it as String to (it in granted) })
            else -> null
        }

    private fun permissionAnswer(answer: Any): Any? {
        onPermissionLaunch()
        return answer.takeIf { denyPermissions || granted.isNotEmpty() }
    }

    private fun record(intent: Intent) {
        started += intent
        onEvent("niyet ${intent.action}")
    }

    private inner class SpyContext(
        base: Context,
    ) : ContextWrapper(base) {
        override fun startActivity(intent: Intent) = record(intent)

        override fun startActivity(
            intent: Intent,
            options: Bundle?,
        ) = record(intent)

        override fun checkPermission(
            permission: String,
            pid: Int,
            uid: Int,
        ): Int = checkSelfPermission(permission)

        override fun checkSelfPermission(permission: String): Int =
            if (permission in granted) PackageManager.PERMISSION_GRANTED else PackageManager.PERMISSION_DENIED
    }

    @Composable
    fun Provide(content: @Composable () -> Unit) {
        val base = LocalContext.current
        val context = remember(base) { SpyContext(base) }
        CompositionLocalProvider(
            LocalContext provides context,
            LocalActivityResultRegistryOwner provides this,
            content = content,
        )
    }
}
