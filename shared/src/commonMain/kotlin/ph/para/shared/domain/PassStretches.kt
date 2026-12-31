package ph.para.shared.domain

import ph.para.shared.model.BesideStop
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.LineFile
import ph.para.shared.model.LngLat
import kotlin.math.floor

/*
 * The green stretches, where a line passes its hintuans. The publish works them out into each line
 * file with a key of what they were worked out against. They are used only while this map gives the
 * same key, since an index and a line file kept from different nights may not agree.
 */

/** The rule the stretches are worked out by. Another number is another rule's file. */
private const val PASS_RULE = 1

private const val MILLIONTHS = 1e6
private const val CENTIMETRES = 100.0
private const val HALF = 0.5

/** Letters and digits, as the website writes a key. */
private const val KEY_RADIX = 36

/** The direction with its full line, once its line file is read. Itself when the file has none. */
public fun withLineFile(
    direction: Direction,
    file: LineFile,
): Direction =
    if (file.line == null) direction else direction.copy(line = file.line, pass = file.pass)

/** Where a direction's line passes its hintuans: its line file's word, else worked out here. */
public fun passStretches(
    direction: Direction,
    hotspots: List<Hotspot>,
): List<List<LngLat>> =
    publishedStretches(direction, hotspots) ?: stretchesPast(direction, hotspots)

/** The stretches its line file brought. Null when it has none, or they are another map's. */
internal fun publishedStretches(
    direction: Direction,
    hotspots: List<Hotspot>,
): List<List<LngLat>>? {
    val pass = direction.pass
    if (pass == null || !isDrawn(direction)) return null
    val boxes = passBoxes(hotspots).associateBy { it.id }
    val beside = pass.beside.mapNotNull { stop -> boxes[stop.hotspotId]?.let { it to stop } }
    // A box this map lacks is another map's.
    val isThisMaps =
        beside.size == pass.beside.size &&
            passKey(boxesReached(direction, hotspots), beside) == pass.key
    return pass.stretches.takeIf { isThisMaps }
}

/** The stretches of a line past each hintuan, worked out afresh. */
internal fun stretchesPast(
    direction: Direction,
    hotspots: List<Hotspot>,
): List<List<LngLat>> {
    val track = Track(direction.points)
    return boxesReached(direction, hotspots).flatMap { box ->
        passesOf(track, hotspotRing(box)).map { it.points }
    }
}

private fun passBoxes(hotspots: List<Hotspot>): List<Hotspot> =
    hotspots.filter { it.kind == HotspotKind.Hintuan && it.area != null }

/** The hintuans whose ground the line reaches, and at which its route stops. */
private fun boxesReached(
    direction: Direction,
    hotspots: List<Hotspot>,
): List<Hotspot> {
    val reach = boundsOf(direction.points)
    return passBoxes(hotspots).filter {
        reach.overlaps(passBounds(hotspotRing(it))) &&
            servedBy(it, direction.route) &&
            !skipsBox(it, direction)
    }
}

/**
 * A short hash of the rule and of each box, by its id and its corners in millionths of a degree,
 * then of each box beside the line, with where its stretch lies. The website's, to the letter.
 */
private fun passKey(
    reached: List<Hotspot>,
    beside: List<Pair<Hotspot, BesideStop>>,
): String {
    val text =
        buildString {
            append(PASS_RULE)
            for (box in reached) append("|${box.id}:${cornersOf(box)}")
            for ((box, stop) in beside) {
                val (from, to) = whole(stop.fromM, CENTIMETRES) to whole(stop.toM, CENTIMETRES)
                append("|s${box.id}@$from-$to:${cornersOf(box)}")
            }
        }
    return hash53(text).toString(KEY_RADIX)
}

private fun cornersOf(box: Hotspot): String =
    hotspotRing(box).joinToString("") {
        "${whole(it.lng, MILLIONTHS)},${whole(it.lat, MILLIONTHS)};"
    }

/** A half rounds up, as in JavaScript. */
private fun whole(
    value: Double,
    parts: Double,
): Long = floor(value * parts + HALF).toLong()
