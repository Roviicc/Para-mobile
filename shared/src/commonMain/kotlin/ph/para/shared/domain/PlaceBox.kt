package ph.para.shared.domain

import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.haversine

/** A box of a place, by the name written on the ground there. */
public data class PlaceBox(
    val box: Hotspot,
    val label: String,
)

/** The order boxes were drawn in. */
private val AS_DRAWN: Comparator<Hotspot> =
    compareBy<Hotspot, String>(personOrder) { it.createdAt }.thenBy(personOrder) { it.id }

/**
 * Every box of this box's place: its terminals, then its hintuans, each as drawn. Boxes of one
 * written name are numbered in the order they were drawn, "Fairview Teraccess 1".
 */
internal fun placeBoxes(
    hotspot: Hotspot,
    all: List<Hotspot>,
): List<PlaceBox> {
    val key = placeKey(hotspot)
    val drawn = all.filter { placeKey(it) == key }.sortedWith(AS_DRAWN)
    val numbers =
        drawn
            .groupBy { it.name.trim().lowercase() }
            .values
            .filter { it.size > 1 }
            .flatMap { named -> named.mapIndexed { i, box -> box.id to i + 1 } }
            .toMap()
    return drawn.sortedBy { it.kind != HotspotKind.Terminal }.map { box ->
        val name = box.name.trim()
        PlaceBox(box, numbers[box.id]?.let { "$name $it" } ?: name)
    }
}

/**
 * Where a picked box lands the other way round: the same box when the other way passes it, else the
 * nearest box of its place that it does. Null when it passes none.
 */
internal fun boxTheOtherWay(
    box: Hotspot,
    place: List<Hotspot>,
    passesOther: (Hotspot) -> Boolean,
): Hotspot? =
    if (passesOther(box)) {
        box
    } else {
        place
            .filter { it.id != box.id && passesOther(it) }
            .minByOrNull { haversine(it.point, box.point) }
    }
