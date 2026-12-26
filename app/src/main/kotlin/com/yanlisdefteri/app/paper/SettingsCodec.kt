package com.yanlisdefteri.app.paper

import java.io.File
import java.io.StringReader
import java.io.StringWriter
import java.util.Properties

private const val VERSION = "version"
private const val TEMPLATE = "template"
private const val TITLE = "title"
private const val LOGO = "logo"
private const val DATE = "date"
private const val NAME = "name"
private const val PAGE_NUMBER = "pageNumber"
private const val SOURCE = "source"
private const val QR_CODE = "qrCode"
private const val GAP = "gap"
private const val MARGIN = "margin"

internal fun encodeSettings(settings: PaperSettings): String {
    val properties = Properties()
    properties[VERSION] = "1"
    properties[TEMPLATE] = settings.template.name
    settings.customTitle?.let { properties[TITLE] = it }
    settings.logo?.let { properties[LOGO] = it.name }
    properties[DATE] = settings.showDate.toString()
    properties[NAME] = settings.showName.toString()
    properties[PAGE_NUMBER] = settings.showPageNumber.toString()
    properties[SOURCE] = settings.showSource.toString()
    properties[QR_CODE] = settings.showQrCode.toString()
    properties[GAP] = settings.gapMm.toString()
    properties[MARGIN] = settings.marginMm.toString()
    return StringWriter().also { properties.store(it, null) }.toString()
}

/** Metin bozuksa null döner; eksik alanlar varsayılanını alır. */
internal fun decodeSettings(
    text: String,
    logoDirectory: File,
): PaperSettings? {
    val properties = parse(text)?.takeIf { it.getProperty(VERSION) == "1" } ?: return null
    val defaults = PaperSettings()
    return PaperSettings(
        template = PaperTemplate.entries.firstOrNull { it.name == properties.getProperty(TEMPLATE) } ?: defaults.template,
        customTitle = properties.getProperty(TITLE),
        logo = properties.getProperty(LOGO)?.let { File(logoDirectory, it) }?.takeIf { it.isFile },
        showDate = properties.flag(DATE, defaults.showDate),
        showName = properties.flag(NAME, defaults.showName),
        showPageNumber = properties.flag(PAGE_NUMBER, defaults.showPageNumber),
        showSource = properties.flag(SOURCE, defaults.showSource),
        showQrCode = properties.flag(QR_CODE, defaults.showQrCode),
        gapMm = properties.number(GAP, defaults.gapMm, PaperSettings.GAP_RANGE),
        marginMm = properties.number(MARGIN, defaults.marginMm, PaperSettings.MARGIN_RANGE),
    )
}

// Properties yalnız bozuk "\u" kaçışında hata verir.
private fun parse(text: String): Properties? =
    try {
        Properties().apply { load(StringReader(text)) }
    } catch (expected: IllegalArgumentException) {
        null
    }

private fun Properties.flag(
    key: String,
    default: Boolean,
): Boolean = getProperty(key)?.toBooleanStrictOrNull() ?: default

private fun Properties.number(
    key: String,
    default: Int,
    range: IntRange,
): Int = getProperty(key)?.toIntOrNull()?.coerceIn(range) ?: default
