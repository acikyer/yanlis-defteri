package com.yanlisdefteri.app.paper

import android.util.Log
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

private const val TAG = "PaperDraft"

class FilePaperDraft(
    file: File,
    writer: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
) : PaperDraft {
    private val stored = StoredText(file)
    private val scope = CoroutineScope(SupervisorJob() + writer)
    private val state = MutableStateFlow(load())
    private val failed = MutableStateFlow(false)

    override val entries: StateFlow<List<PaperEntry>> = state.asStateFlow()

    /** Son yazma diske ulaşmadıysa true; sıra o sırada yalnız bellektedir. */
    val saveFailed: StateFlow<Boolean> = failed.asStateFlow()

    override fun add(ids: List<Long>) =
        change { current ->
            val present = current.map { it.questionId }.toSet()
            current + ids.distinct().filterNot { it in present }.map { PaperEntry(it) }
        }

    override fun remove(id: Long) = change { current -> current.filterNot { it.questionId == id } }

    override fun move(
        from: Int,
        to: Int,
    ) = change { current ->
        if (from !in current.indices || to !in current.indices) {
            current
        } else {
            current.toMutableList().apply { add(to, removeAt(from)) }
        }
    }

    override fun setScale(
        id: Long,
        scale: PaperScale,
    ) = change { current -> current.map { if (it.questionId == id) it.copy(scale = scale) else it } }

    override fun retain(ids: Set<Long>) = change { current -> current.filter { it.questionId in ids } }

    private fun change(transform: (List<PaperEntry>) -> List<PaperEntry>) {
        val before = state.getAndUpdate(transform)
        if (before != state.value) scope.launch { persist() }
    }

    private fun persist() {
        try {
            stored.write(state.value.joinToString("") { "${it.questionId} ${it.scale.name}\n" })
            failed.value = false
        } catch (e: IOException) {
            Log.e(TAG, "Sıra kaydedilemedi", e)
            failed.value = true
        }
    }

    private fun load(): List<PaperEntry> {
        val lines =
            stored
                .read()
                ?.lines()
                ?.filter { it.isNotBlank() }
                .orEmpty()
        val entries = lines.mapNotNull(::parse).distinctBy { it.questionId }
        if (entries.size != lines.size) {
            Log.w(TAG, "Sıra dosyasında okunamayan satır var")
            stored.keepCopy()
        }
        return entries
    }

    private fun parse(line: String): PaperEntry? {
        val parts = line.split(' ')
        val id = parts.first().toLongOrNull()
        val scale = PaperScale.entries.firstOrNull { it.name == parts.getOrNull(1) }
        return if (id != null && scale != null && parts.size == 2) PaperEntry(id, scale) else null
    }
}
