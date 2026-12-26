package com.yanlisdefteri.data.exam

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.yanlisdefteri.data.db.ExamEntity

/** Duvar saati değişse de ilerleyen sayaç ve cihazın kaçıncı açılışı olduğu. */
internal interface BootClock {
    fun elapsedMillis(): Long

    fun bootCount(): Int
}

internal class AndroidBootClock(
    private val context: Context,
) : BootClock {
    override fun elapsedMillis(): Long = SystemClock.elapsedRealtime()

    override fun bootCount(): Int =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, ExamEntity.UNKNOWN_BOOT)
}
