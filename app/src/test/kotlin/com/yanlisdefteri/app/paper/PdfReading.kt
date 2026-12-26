package com.yanlisdefteri.app.paper

import java.io.File
import java.util.zip.InflaterInputStream

/** Testler için yalnız bu yazıcının ürettiği biçimi okuyan küçük PDF okuyucu. */
class PdfReading(
    file: File,
) {
    val bytes: ByteArray = file.readBytes()
    val text = String(bytes, Charsets.ISO_8859_1)
    val objects: Map<Int, String> =
        Regex("(\\d+) 0 obj\n(.*?)\nendobj", RegexOption.DOT_MATCHES_ALL)
            .findAll(text)
            .associate { it.groupValues[1].toInt() to it.groupValues[2] }

    fun stream(id: Int): ByteArray {
        val body = objects.getValue(id)
        val length =
            Regex("/Length (\\d+)")
                .findAll(body.substringBefore("stream\n"))
                .last()
                .groupValues[1]
                .toInt()
        val start = body.indexOf("stream\n") + "stream\n".length
        return body.substring(start, start + length).toByteArray(Charsets.ISO_8859_1)
    }

    fun inflated(id: Int): ByteArray = InflaterInputStream(stream(id).inputStream()).readBytes()

    fun dictionaries(marker: String): List<String> = objects.values.filter { marker in it.substringBefore("stream\n") }

    fun reference(
        body: String,
        key: String,
    ): Int =
        Regex("$key \\[?(\\d+) 0 R")
            .find(body)
            ?.groupValues
            ?.get(1)
            ?.toInt() ?: error("$key yok")

    /** Sayfa içeriklerindeki metinler, ToUnicode tablolarıyla çözülmüş. */
    fun pageTexts(): List<List<String>> =
        dictionaries("/Type /Page ").map { page ->
            val fonts =
                listOf("F1", "F2").associateWith { name ->
                    unicodeMap(reference(objects.getValue(reference(page, "/$name")), "/ToUnicode"))
                }
            val content = String(inflated(reference(page, "/Contents")), Charsets.US_ASCII)
            Regex("BT /(F\\d) .*?<([0-9A-F]*)> Tj ET")
                .findAll(content)
                .map { match ->
                    val map = fonts.getValue(match.groupValues[1])
                    match.groupValues[2].chunked(4).joinToString("") { map.getValue(it) }
                }.toList()
        }

    private fun unicodeMap(id: Int): Map<String, String> =
        Regex("<([0-9A-F]{4})> <([0-9A-F]+)>")
            .findAll(String(inflated(id), Charsets.US_ASCII))
            .associate { match ->
                val units = match.groupValues[2].chunked(4).map { it.toInt(16).toChar() }
                match.groupValues[1] to String(units.toCharArray())
            }
}
