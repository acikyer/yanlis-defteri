package com.yanlisdefteri.app.ui.edit

import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.geometry.QuarterTurn
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.question.QuestionRepository

/** Kırpma ekranının gördükleri ve yeniden denemede ikinci kez eklenmeyecek çerçeveler. */
private class CropSession(
    val turns: Int,
    val shown: Set<String>,
) {
    val added = mutableListOf<NormRect>()
}

/** Çerçeve değişikliklerini sorulara uygular; çağıran sırayı kilitle korur. */
internal class PhotoSplitter(
    private val questions: QuestionRepository,
    private val requeue: PhotoRequeue,
    private val rewriter: QuestionRewriter,
) {
    private val sessions = mutableMapOf<String, CropSession>()

    fun opened(
        photoId: String,
        turns: Int,
        found: List<QuestionEntity>,
    ) {
        sessions[photoId] = CropSession(turns, found.map { it.id }.toSet())
    }

    /** false: ekrandaki çerçeveler eskimiş, hiçbir şey değiştirilmedi. */
    suspend fun split(
        photoId: String,
        originalPath: String,
        found: List<QuestionEntity>,
        frames: List<CropFrame>,
    ): Boolean {
        // Oturum yoksa ya da sorusuz açılan fotoğrafa soru geldiyse ekran eskimiştir.
        val session = sessions[photoId]?.takeUnless { it.shown.isEmpty() && found.isNotEmpty() } ?: return false
        if (found.isEmpty()) {
            val regions = frames.map { it.photoRegion(session.turns) }
            check(requeue.reprocess(photoId, regions, session.turns)) { "Fotoğraf yeniden sıraya alınamadı" }
        } else {
            reframe(session, photoId, originalPath, found, frames)
        }
        return true
    }

    /** Sıra önemli: silme en sonda, çünkü son soru silinirse fotoğrafın orijinali de gider. */
    private suspend fun reframe(
        session: CropSession,
        photoId: String,
        originalPath: String,
        found: List<QuestionEntity>,
        frames: List<CropFrame>,
    ) {
        redraw(originalPath, found, frames, session.turns)
        val fresh =
            frames
                .filter { it.questionId == null }
                .map { it.photoRegion(session.turns) }
                .filterNot { box -> session.added.any { it.sameAs(box) } }
        if (fresh.isNotEmpty()) {
            requeue.addRegions(photoId, fresh, session.turns)
            session.added += fresh
        }
        val kept = frames.mapNotNull { it.questionId }.toSet()
        val removed = found.map { it.id }.filter { it in session.shown && it !in kept }
        if (removed.isNotEmpty()) questions.delete(removed)
    }

    /** Ekran çerçevesi dönmüş görüntüdedir; sıraya dönüşsüz koordinat gider. */
    private fun CropFrame.photoRegion(turns: Int): NormRect = QuarterTurn.box(box.toNormRect(), -turns)

    private suspend fun redraw(
        originalPath: String,
        found: List<QuestionEntity>,
        frames: List<CropFrame>,
        turns: Int,
    ) {
        val byId = found.associateBy { it.id }
        val changed =
            frames.mapNotNull { frame ->
                val question = byId[frame.questionId] ?: return@mapNotNull null
                val box = frame.box.toNormRect()
                val same = box.sameAs(question.recipe.turnedTo(turns).area())
                if (same) null else question to box
            }
        if (changed.isEmpty()) return
        rewriter.withFullPhoto(originalPath) { photo ->
            changed.forEach { (question, box) ->
                val recipe =
                    question.recipe
                        .turnedTo(turns)
                        .copy(corners = null, crop = box, cropExact = true)
                        .turnedTo(question.recipe.quarterTurns)
                rewriter.replace(question, photo, recipe)
            }
        }
    }
}
