package com.yanlisdefteri.app.testing.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.toSize

internal val isInteractive =
    SemanticsMatcher("dokunulabilir ya da yazılabilir") { node ->
        val config = node.config
        config.contains(SemanticsActions.OnClick) ||
            config.contains(SemanticsActions.OnLongClick) ||
            config.contains(SemanticsProperties.ToggleableState) ||
            config.contains(SemanticsActions.SetProgress) ||
            config.contains(SemanticsActions.SetText)
    }

internal val isScrollContainer =
    SemanticsMatcher("kaydırılabilir") { node ->
        node.config.contains(SemanticsActions.ScrollBy) && !node.config.contains(SemanticsActions.SetText)
    }

internal val SemanticsNode.scrollParent: SemanticsNode?
    get() = generateSequence(parent) { it.parent }.firstOrNull(isScrollContainer::matches)

internal fun hasId(id: Int) = SemanticsMatcher("id=$id") { it.id == id }

/** `performScrollTo` yalnız en yakın listeyi kaydırır; dıştan içe bütün kaydırılan atalar sırayla getirilir. */
internal fun ComposeTestRule.scrollIntoView(id: Int) {
    val node = onAllNodes(hasId(id)).fetchSemanticsNodes(atLeastOneRootRequired = false).firstOrNull() ?: return
    val chain = generateSequence(node) { it.scrollParent }.filter { it.scrollParent != null }.map { it.scrollTarget.id }.toList()
    chain.asReversed().forEach {
        onNode(hasId(it)).performScrollTo()
        waitForIdle()
    }
}

// performScrollTo metin alanını liste sayar; alanın içindeki öğe yerine alan getirilir.
private val SemanticsNode.scrollTarget: SemanticsNode
    get() = generateSequence(parent) { it.parent }.lastOrNull { it.isScrollingField } ?: this

private val SemanticsNode.isScrollingField: Boolean
    get() = config.contains(SemanticsActions.ScrollBy) && config.contains(SemanticsActions.SetText)

internal val SemanticsNode.isAdjustable: Boolean
    get() = config.contains(SemanticsActions.SetProgress)

internal val SemanticsNode.isEnabled: Boolean
    get() = !config.contains(SemanticsProperties.Disabled)

internal val SemanticsNode.isClickable: Boolean
    get() =
        config.contains(SemanticsActions.OnClick) ||
            config.contains(SemanticsActions.OnLongClick) ||
            config.contains(SemanticsProperties.ToggleableState)

/** Açıklamalar ve görünen yazılar birlikte addır: birleşik kartta görsel açıklaması başlığı gizlemesin. */
internal fun SemanticsNode.labels(): List<String> {
    val described = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
    val written = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
    val names = (described + written).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    return if (names.size > 1) listOf(names.joinToString(", ")) + names else names
}

internal val SemanticsNode.displayName: String
    get() = labels().firstOrNull() ?: "(etiketsiz)"

/** Dokunma alanı: yerleşimde ayrılan yer ile sistemin dokunuşu kabul ettiği alanın küçüğü. */
internal fun SemanticsNode.targetSizeDp(): Pair<Float, Float> {
    val density = layoutInfo.density.density
    // Compose dokunma sınırını yalnız tıklanabilirde büyütür; sürgü ve alan için ayrılan yer ölçüdür.
    val reserved = Size(layoutInfo.width.toFloat(), layoutInfo.height.toFloat())
    val touch = if (isClickable) touchBoundsInRoot.size else reserved
    return minOf(touch.width, reserved.width) / density to minOf(touch.height, reserved.height) / density
}

internal fun SemanticsNode.touchSizeDp(): Pair<Float, Float> {
    val density = layoutInfo.density.density
    return touchBoundsInRoot.width / density to touchBoundsInRoot.height / density
}

internal fun SemanticsNode.isShown(): Boolean {
    var root = this
    while (true) root = root.parent ?: break
    // Kırpmayan ebeveyn ekran dışındaki öğeyi sınırlarıyla bırakır.
    val bounds = boundsInRoot.intersect(Rect(Offset.Zero, root.size.toSize()))
    // Ekrandan büyük öğe hiçbir konumda bütün görünmez; yarısı yeterlidir.
    val width = minOf(size.width, root.size.width / 2)
    val height = minOf(size.height, root.size.height / 2)
    return size.width > 0 && size.height > 0 && bounds.width >= width - 1 && bounds.height >= height - 1
}
