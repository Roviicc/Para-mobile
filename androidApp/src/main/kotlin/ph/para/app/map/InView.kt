package ph.para.app.map

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ph.para.shared.model.LngLat

/** A card that closed, for the map to be given back as the card found it. */
internal class ClosedCard(
    val openedAt: Double,
    val from: Double,
    val trip: FramedTrip?,
    val ghostAt: LngLat?,
)

/**
 * What the commuter looks at, which a sheet that moves keeps in the middle (the website's
 * camera-subject.ts): their own dot, a trip taken in whole, the point that the ghost marks, or else
 * the one that is in the middle.
 */
internal class InView {
    /** Where the commuter's dot is, while the map follows them. */
    var commuterAt: () -> LngLat? = { null }

    /** How the map is turned while it follows them, in degrees. Null leaves it as it is. */
    var commuterFaces: Double? = null

    var trip: FramedTrip? = null

    /** Null while the ghost is in the middle of what is in sight, or there is none. */
    var ghostAt by mutableStateOf<LngLat?>(null)

    var closed: ClosedCard? = null

    /** What stays in the middle, through one move of the sheet after another. */
    private var kept: LngLat? = null

    /** The commuter moved the map, and nobody has been told yet what is in the middle now. */
    var isUnread = false

    /** From now on it is whatever is in the middle then. */
    fun letGo() {
        closed = null
        kept = null
    }

    /** A flight has brought this to the middle, whatever the sheet has done meanwhile. */
    fun land(at: LngLat) {
        kept = at
    }

    /**
     * Settles which point is kept, if none is yet.
     *
     * @param isCard no ghost is out over the map.
     */
    fun keep(
        map: SheetsMap,
        isCard: Boolean,
        above: Double,
    ) {
        if (kept != null) return
        val marked =
            when {
                closed != null -> closed?.ghostAt
                isCard -> null
                else -> ghostAt
            }
        val middle = marked ?: map.middleAbove(above)
        kept = middle
        // It goes along, and is out again as soon as a card closes.
        if (!isCard && ghostAt == null) ghostAt = middle
    }

    /** The camera with what is kept in the middle, clear of so much of a sheet. */
    fun cameraAbove(
        above: Double,
        now: MapCamera,
        size: MapSize,
    ): SheetCamera {
        val inWhole = if (closed == null) trip else closed?.trip
        return if (inWhole == null) {
            val at = commuterAt()
            val turned = commuterFaces.takeIf { at != null } ?: now.bearing
            SheetCamera(now.copy(middle = at ?: kept ?: now.middle, bearing = turned), above)
        } else {
            cameraOn(inWhole, size, above, now)
        }
    }
}
