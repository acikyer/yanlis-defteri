package com.yanlisdefteri.app.ui.edit

import kotlinx.serialization.Serializable

private const val HISTORY_LIMIT = 20
private const val MARGIN = 0.05f

@Serializable
data class DraftFrame(
    val key: Int,
    val questionId: String?,
    val box: CropBox,
)

@Serializable
data class DraftStep(
    val frames: List<DraftFrame>,
    val selected: Int,
)

/** Kaydedilmemiş çerçeveler; numara listedeki sıradır. */
@Serializable
data class CropDraft(
    val frames: List<DraftFrame>,
    val selected: Int,
    val history: List<DraftStep> = emptyList(),
    val dragOrigin: DraftStep? = null,
) {
    fun select(key: Int): CropDraft = copy(selected = key)

    // Ekle, sil ve geri al, ikinci parmakla sürükleme sürerken de gelebilir: açık adım önce kapanır.
    fun add(): CropDraft =
        with(endDrag()) {
            val key = (frames + history.flatMap { it.frames }).maxOf { it.key } + 1
            val frame = DraftFrame(key, null, freeBox(frames.map { it.box }))
            remember(current()).copy(frames = ordered(frames + frame), selected = key)
        }

    fun delete(): CropDraft =
        with(endDrag()) {
            if (frames.size <= 1) return this
            val index = frames.indexOfFirst { it.key == selected }
            val left = frames.filterNot { it.key == selected }
            val next = left[index.coerceIn(0, left.lastIndex)].key
            remember(current()).copy(frames = left, selected = next)
        }

    /** Tek adımlık değişiklik: klavye ve ekran okuyucu eylemleri. */
    fun change(
        key: Int,
        transform: (CropBox) -> CropBox,
    ): CropDraft = startDrag(key).drag(transform).endDrag()

    fun startDrag(key: Int): CropDraft {
        val closed = endDrag()
        // İkinci parmak basılı tutulan çerçeveyi silmiş ya da geri almış olabilir.
        if (closed.frames.none { it.key == key }) return closed
        return closed.copy(selected = key, dragOrigin = DraftStep(closed.frames, key))
    }

    /** `transform` sürükleme başındaki kutuya uygulanır; sıra bırakınca yenilenir. */
    fun drag(transform: (CropBox) -> CropBox): CropDraft {
        val origin = dragOrigin ?: return this
        val start = origin.frames.first { it.key == origin.selected }
        val box = transform(start.box)
        return copy(frames = frames.map { if (it.key == start.key) it.copy(box = box) else it })
    }

    fun endDrag(): CropDraft {
        val origin = dragOrigin ?: return this
        val done = copy(dragOrigin = null)
        return if (frames == origin.frames) done else done.remember(origin).copy(frames = ordered(frames))
    }

    fun undo(): CropDraft =
        with(endDrag()) {
            val step = history.lastOrNull() ?: return this
            CropDraft(step.frames, step.selected, history.dropLast(1))
        }

    private fun current() = DraftStep(frames, selected)

    private fun remember(step: DraftStep) = copy(history = (history + step).takeLast(HISTORY_LIMIT))

    companion object {
        fun of(
            frames: List<CropFrame>,
            questionId: String?,
        ): CropDraft {
            val given = frames.ifEmpty { listOf(CropFrame(null, CropBox(MARGIN, MARGIN, 1 - MARGIN, 1 - MARGIN))) }
            val drafts = ordered(given.mapIndexed { index, frame -> DraftFrame(index, frame.questionId, frame.box) })
            val selected = drafts.firstOrNull { questionId != null && it.questionId == questionId } ?: drafts.first()
            return CropDraft(drafts, selected.key)
        }

        private fun ordered(frames: List<DraftFrame>) = readingOrder(frames) { it.box }
    }
}

fun CropDraft.toFrames(): List<CropFrame> = frames.map { CropFrame(it.questionId, it.box) }
