package ph.para.shared.domain

import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.LngLat

/** Boxes of one name no farther apart than this are the two sides of one road, and share a label. */
private const val SAME_HINTUAN_M = 100

/** A name on the map, and the boxes it is for. */
public data class HotspotMapLabel(
    val hotspotIds: List<String>,
    val kind: HotspotKind,
    val name: String,
    val at: LngLat,
)

/** The names the map writes on the drawn boxes: one for each, or halfway between those that share. */
public fun hotspotMapLabels(hotspots: List<Hotspot>): List<HotspotMapLabel> {
    val groups = mutableListOf<MutableList<BoxMiddle>>()
    for (box in hotspots.mapNotNull(::middleOf)) {
        val near =
            groups.find { group ->
                group.first().key == box.key &&
                    group.any { haversine(it.at, box.at) <= SAME_HINTUAN_M }
            }
        if (near == null) groups += mutableListOf(box) else near += box
    }
    return groups.map { boxes ->
        val first = boxes.first().hotspot
        HotspotMapLabel(
            hotspotIds = boxes.map { it.hotspot.id },
            kind = first.kind,
            name = nameOnMap(first),
            at =
                LngLat(
                    lng = boxes.sumOf { it.at.lng } / boxes.size,
                    lat = boxes.sumOf { it.at.lat } / boxes.size,
                ),
        )
    }
}

private class BoxMiddle(
    val hotspot: Hotspot,
    val at: LngLat,
) {
    val key = hotspot.kind to hotspot.name.trim().lowercase()
}

private fun middleOf(hotspot: Hotspot): BoxMiddle? {
    // A ring comes back to its first corner, so three corners are four points.
    val ring = hotspot.area?.firstOrNull()?.takeIf { it.distinct().size > 2 } ?: return null
    val middle =
        LngLat(
            lng = (ring.minOf { it.lng } + ring.maxOf { it.lng }) / 2,
            lat = (ring.minOf { it.lat } + ring.maxOf { it.lat }) / 2,
        )
    return BoxMiddle(hotspot, middle)
}
