package com.yanlisdefteri.app.paper

import android.util.Log
import com.yanlisdefteri.core.sheet.QuestionSize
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
import java.net.URLDecoder
import java.net.URLEncoder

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

    override fun add(ids: List<String>) =
        change { current ->
            val present = current.map { it.questionId }.toSet()
            current + ids.distinct().filterNot { it in present }.map { PaperEntry(it) }
        }

    override fun remove(id: String) = change { current -> current.filterNot { it.questionId == id } }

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

    override fun setSize(
        id: String,
        size: QuestionSize,
    ) = change { current -> current.map { if (it.questionId == id) it.copy(size = size) else it } }

    override fun retain(ids: Set<String>) = change { current -> current.filter { it.questionId in ids } }

    private fun change(transform: (List<PaperEntry>) -> List<PaperEntry>) {
        val before = state.getAndUpdate(transform)
        if (before != state.value) scope.launch { persist() }
    }

    private fun persist() {
        try {
            stored.write(state.value.joinToString("") { "${encode(it.questionId)} ${it.size.name}\n" })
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
        val id = decode(parts.first())
        val size = QuestionSize.entries.firstOrNull { it.name == parts.getOrNull(1) }
        return if (!id.isNullOrEmpty() && size != null && parts.size == 2) PaperEntry(id, size) else null
    }
}

// Boşluk ve satır sonu satır biçimini bozmasın; uuid olduğu gibi kalır.
private fun encode(id: String): String = URLEncoder.encode(id, Charsets.UTF_8.name())

private fun decode(text: String): String? =
    try {
        URLDecoder.decode(text, Charsets.UTF_8.name())
    } catch (expected: IllegalArgumentException) {
        null
    }
