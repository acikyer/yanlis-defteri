package com.yanlisdefteri.app.paper

import android.content.Intent
import android.graphics.Bitmap
import java.io.File

data class PaperPdf(
    val file: File,
    /** Kullanıcının gördüğü ad, uzantısı dahil. */
    val displayName: String,
    val pageCount: Int,
    val sizeBytes: Long,
    /** Basılınca 300 dpi altında kalan sorular. */
    val softQuestionIds: Set<String> = emptySet(),
    /** Sayfaya sığması için olağan yazı boyunun altına küçültülen soru sayısı. */
    val shrunkCount: Int = 0,
)

fun interface PaperPdfMaker {
    /** Aynı anda gelen istekler sıraya girer; iptal edilirse yarım dosya bırakmaz. */
    suspend fun make(request: PaperRequest): PaperPdf
}

fun interface PdfPageRenderer {
    /** Sayfayı A4 oranında, verilen genişlikte ve beyaz zeminde çizer. */
    suspend fun render(
        file: File,
        pageIndex: Int,
        widthPx: Int,
    ): Bitmap
}

sealed interface SaveResult {
    /** [location] kullanıcıya gösterilen klasör, örneğin "İndirilenler". */
    data class Saved(
        val location: String,
        val count: Int,
    ) : SaveResult

    data object Failed : SaveResult
}

interface PaperExporter {
    suspend fun savePdf(pdf: PaperPdf): SaveResult

    /** Her sayfayı 2480 × 3508 PNG olarak galeriye yazar. */
    suspend fun saveImages(pdf: PaperPdf): SaveResult
}

/** Paylaşma ekranını açan intent'ler; WhatsApp kurulu değilse genel paylaşma penceresi döner. */
interface PaperSharer {
    fun whatsAppIntent(pdf: PaperPdf): Intent

    fun shareIntent(pdf: PaperPdf): Intent
}
