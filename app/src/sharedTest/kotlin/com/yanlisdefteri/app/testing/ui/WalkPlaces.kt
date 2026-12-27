package com.yanlisdefteri.app.testing.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsNode
import kotlin.math.abs

private const val TOLERANCE = 4f

/** Kimlikten bağımsız yer: kaydırılan ataların ve düğmenin kendi içerik içindeki konumu. */
internal data class Place(
    val name: String,
    val trail: List<Offset>,
) {
    fun isAt(other: Place): Boolean =
        name == other.name &&
            trail.size == other.trail.size &&
            trail.zip(other.trail).all { (a, b) -> abs(a.x - b.x) <= TOLERANCE && abs(a.y - b.y) <= TOLERANCE }
}

/** Bir gezintide görülen düğme; [index] aynı düğmenin her görülüşünde aynıdır. */
internal class Spot(
    val index: Int,
    val node: SemanticsNode,
    val place: Place,
)

private data class Sighting(
    val name: String,
    val position: Offset,
)

/** Her listenin ne kadar kaydığını kalan düğmelerden ölçüp görülenleri içerik konumuyla tanır. */
internal class WalkPlaces {
    private val scrolled = mutableMapOf<Int, Offset>()
    private val last = mutableMapOf<Int, Map<Int, Sighting>>()
    private val asked = mutableMapOf<Int, Offset>()
    private val known = mutableListOf<Place>()
    private val byId = mutableMapOf<Pair<Int, String>, Int>()

    /** Liste başa sarıldı: içerik konumu artık buradan sayılır. */
    fun atStart(container: Int) {
        scrolled[container] = Offset.Zero
        last.remove(container)
        asked.remove(container)
    }

    fun asked(
        container: Int,
        distance: Offset,
    ) {
        asked[container] = distance
    }

    /** Başa sarılmamış listedeki düğmelerin içerik konumu bilinmez; onlar atlanır. */
    fun spot(nodes: List<SemanticsNode>): List<Spot> {
        nodes.groupBy { it.scrollParent?.id }.forEach { (container, inside) -> container?.let { measure(it, inside) } }
        val taken = mutableSetOf<Int>()
        return nodes.mapNotNull { node ->
            val place = placeOf(node) ?: return@mapNotNull null
            val key = node.id to place.name
            // Yapışkan başlık yerinde kalır; aynı kimlik aynı düğmedir.
            val index = byId[key] ?: known.indices.firstOrNull { it !in taken && known[it].isAt(place) } ?: known.size
            if (index == known.size) known += place
            byId[key] = index
            taken += index
            Spot(index, node, place)
        }
    }

    private fun measure(
        container: Int,
        inside: List<SemanticsNode>,
    ) {
        val before = last[container].orEmpty()
        val now =
            inside.associate {
                val origin = it.scrollParent?.positionInRoot ?: Offset.Zero
                it.id to Sighting(it.displayName, it.positionInRoot - origin)
            }
        val moved = movement(before, now, asked.remove(container))
        scrolled[container]?.let { scrolled[container] = it + moved }
        last[container] = now
    }

    // Bütün düğmeler yeniden kurulduysa kayma aynı adlılardan, o da yoksa istenen mesafeden bulunur.
    private fun movement(
        before: Map<Int, Sighting>,
        now: Map<Int, Sighting>,
        distance: Offset?,
    ): Offset {
        val kept = now.entries.mapNotNull { (id, seen) -> before[id]?.let { it.position - seen.position } }
        // Yapışkan başlık yerinde kalır; başkaları kaydıysa kaymayı o belirlemez.
        val moved = kept.filterNot { abs(it.x) <= TOLERANCE && abs(it.y) <= TOLERANCE }.ifEmpty { kept }
        if (moved.isNotEmpty() || distance == null) return moved.mostCommon() ?: Offset.Zero
        val named =
            now.values.flatMap { seen ->
                before.values.filter { it.name == seen.name }.map { it.position - seen.position }
            }
        val possible = named.filter { it.x in -TOLERANCE..distance.x + TOLERANCE && it.y in -TOLERANCE..distance.y + TOLERANCE }
        return possible.mostCommon() ?: distance
    }

    private fun List<Offset>.mostCommon(): Offset? = groupingBy { it }.eachCount().maxByOrNull { it.value }?.key

    private fun placeOf(node: SemanticsNode): Place? {
        val trail = mutableListOf<Offset>()
        var current = node
        while (true) {
            val container = current.scrollParent ?: break
            val offset = scrolled[container.id] ?: return null
            trail += current.positionInRoot - container.positionInRoot + offset
            current = container
        }
        trail += current.positionInRoot
        return Place(node.displayName, trail)
    }
}
