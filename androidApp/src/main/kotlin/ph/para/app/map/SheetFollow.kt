package ph.para.app.map

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ph.para.app.sheet.SheetState
import ph.para.shared.model.LngLat
import kotlin.math.abs
import kotlin.math.min

/** Nearer than this, in dp, the map stands clear of the sheet already. */
private const val NEAR_ENOUGH_DP = 0.5

/** The map, as a sheet over it moves it. Lengths are in dp. */
internal interface SheetsMap {
    val size: MapSize

    /** The camera as it is, also in the middle of a move. */
    fun camera(): MapCamera

    /** How much the camera's own middle stands clear of at the map's foot. */
    fun roomBelow(): Double

    /** The point in the middle of what shows above so much of a sheet. */
    fun middleAbove(above: Double): LngLat

    /** Goes there at once, to be drawn in this frame. */
    fun moveTo(camera: SheetCamera)

    /** The app is about to move it some other way. */
    fun leave()
}

/**
 * The sheet in sight.
 *
 * @property level how many sheets were opened one over another to come to it. Nought for the first.
 * @property isCard a route, a place or a list, under which there is no ghost of the map's middle.
 * @property holds what is on it. Another thing may come onto a sheet that stays.
 */
internal data class SheetOnMap(
    val state: SheetState,
    val level: Int,
    val isCard: Boolean,
    val holds: Any?,
)

/** How high the sheet of each level stood as it first came to rest. */
private class OpenedSheets {
    private val heights = mutableMapOf<Int, Double>()

    fun onRest(
        level: Int,
        covered: Double,
    ) {
        if (level !in heights) heights[level] = covered
    }

    /** @return how high the last one opened, if it closed for the next to be seen again. */
    fun turnTo(
        last: SheetOnMap?,
        next: SheetOnMap?,
    ): Double? {
        val isClosed = last != null && next != null && next.level < last.level
        val openedAt = heights[last?.level].takeIf { isClosed }
        heights.keys.removeAll {
            next == null || it > next.level || (!isClosed && it == next.level)
        }
        return openedAt
    }
}

/** A move that the app makes, until it is over. */
private class AppMove(
    val isFlight: Boolean,
)

private class CatchUp(
    val sinceMs: Long,
    val gap: CameraGap,
)

/**
 * Keeps what the commuter looks at in the middle of the map in sight as the sheet over it moves, in
 * the sheet's own frame (the website's sheet-follow.ts): under a finger, and through its throw and
 * its glide to rest. That is the commuter while the map follows them, a trip that was taken in
 * whole, which is fitted again above the sheet, and otherwise the point that is in the middle.
 *
 * Only a sheet's own moves are followed. One that opens leaves the map where it is, and a card that
 * closes gives it back as it found it. A flight ends before the sheet is caught up with, and a
 * finger on the map has it let go of the sheet until that rests.
 *
 * @param nowMs a clock that only goes on.
 */
@Stable
internal class SheetFollow(
    private val nowMs: () -> Long,
) {
    /** Null until the map is there. */
    var map: SheetsMap? = null

    /** Asked for no animations: the map moves once, as the sheet comes to rest. */
    var isStill = false

    /**
     * The map came to rest where a sheet took it. The point in the middle comes along only when it is
     * news: a sheet that takes the map out of a finger's throw has nobody else tell of it.
     */
    var onRest: (MapCamera, middle: LngLat?) -> Unit = { _, _ -> }

    val inView = InView()

    /** The sheet waits for the map to get where the app takes it. */
    val isInFlight: Boolean
        get() = appMove?.isFlight == true

    /** The app moves the map, and no sheet has taken over. */
    val isAppMoving: Boolean
        get() = appMove != null

    /** The map goes with a sheet, or has yet to catch up with one. */
    var isMoving by mutableStateOf(false)
        private set

    private var shown: SheetOnMap? = null

    /** What the camera stands clear of: the sheet, once it has caught up with it. */
    private var above = 0.0

    /** How much the sheet covered when it was last looked at. */
    private var seen = 0.0

    /** Whether the sheet has come to rest since it opened. Until then it is still opening. */
    private var hasRested = false
    private var isHandOn = false
    private val opened = OpenedSheets()
    private var catchUp: CatchUp? = null

    /** What is in the middle has gone elsewhere, and is to be caught up with from the camera's place. */
    var isLate = false

    /** A sheet has moved the map since it last rested. */
    private var hasMovedMap = false

    private var appMove: AppMove? = null

    /** What is in sight now. Null for no sheet that covers the map. */
    fun show(next: SheetOnMap?) {
        val last = shown
        shown = next
        if (last?.state != next?.state || last?.level != next?.level) {
            val openedAt = opened.turnTo(last, next)
            letGo()
            // A flight says itself where the map goes, whatever closed, and so does the commuter.
            if (openedAt != null && !isInFlight && inView.commuterAt() == null) {
                inView.closed = ClosedCard(openedAt, from = above, inView.trip, inView.ghostAt)
            }
            hasRested = false
            isMoving = false
        }
        if (last?.holds != next?.holds) inView.trip = null
        onSheet()
    }

    /** A frame in which the sheet may have stood still. */
    fun onFrame() {
        // One that glides says so itself, after it has moved.
        if (shown?.state?.isGliding != true) onSheet()
    }

    /**
     * A finger came down on the map.
     *
     * @param hasMoved and has moved it.
     */
    fun onHand(hasMoved: Boolean) {
        if (isMoving) isHandOn = true
        if (isMoving || hasMoved) letGo()
        if (hasMoved) {
            appMove = null
            // Where that leaves the map is told as the map itself rests.
            hasMovedMap = false
            inView.isUnread = true
            inView.trip = null
            inView.ghostAt = null
            map?.leave()
        }
    }

    /**
     * The app moves the map.
     *
     * @param isFlight the sheet waits for it to end. It takes over from any other move.
     * @param trip what the move takes in whole.
     * @return to be told once the move is over, or given up.
     */
    fun onAppMove(
        isFlight: Boolean,
        trip: FramedTrip? = null,
    ): () -> Unit {
        val own = AppMove(isFlight)
        appMove = own
        letGo()
        inView.ghostAt = null
        inView.trip = trip
        map?.leave()
        return { if (appMove == own) end(own) }
    }

    private fun end(move: AppMove) {
        appMove = null
        if (!move.isFlight) return
        val map = map ?: return
        above = map.roomBelow()
        inView.land(map.middleAbove(above))
    }

    private fun letGo() {
        catchUp = null
        isLate = false
        inView.letGo()
    }

    /** The sheet has moved, or come to rest. */
    fun onSheet() {
        val map = map ?: return
        val shown = shown?.takeIf { it.state.isMeasured } ?: return
        val sheet = shown.state
        // Behind the status bar there is no map in sight for it to cover.
        val covered = min(sheet.shownDp.toDouble(), map.size.tall)
        if (sheet.isHeld) inView.closed = null
        val isGivenBack = inView.closed != null
        val isFollowed = (hasRested || sheet.isHeld || isGivenBack) && !isHandOn
        if (sheet.isHeld || sheet.isAtRest) {
            hasRested = true
            opened.onRest(shown.level, covered)
        }
        if (!isFollowed) above = covered
        val isCaughtUp = !isFollowed || keepUp(map, shown, covered)
        seen = covered
        if (sheet.isAtRest && isCaughtUp) rest(covered) else isMoving = isFollowed
    }

    /** @return whether the camera has caught up with the sheet. */
    private fun keepUp(
        map: SheetsMap,
        shown: SheetOnMap,
        covered: Double,
    ): Boolean {
        val to = inView.closed?.run { givenBack(openedAt, from, covered) } ?: covered
        return when {
            isInFlight || (isStill && !shown.state.isAtRest) -> false
            catchUp == null && !isLate && abs(to - above) <= NEAR_ENOUGH_DP -> true
            else -> moveTo(to, map, shown)
        }
    }

    private fun moveTo(
        to: Double,
        map: SheetsMap,
        shown: SheetOnMap,
    ): Boolean {
        val now = map.camera()
        if (isLate) catchUp = null
        inView.keep(map, shown.isCard, above)
        val started =
            catchUp ?: run {
                // A sheet that went on from there is gone along with, and not caught up with.
                val due = if (inView.closed == null) seen else to
                // By the map's own projection: in the middle of a move the camera it tells of is older.
                val below = map.roomBelow()
                val from = SheetCamera(now.copy(middle = map.middleAbove(below)), below)
                CatchUp(nowMs(), CameraGap(from, inView.cameraAbove(due, now, map.size)))
            }
        catchUp = started
        isLate = false
        hasMovedMap = true
        val left = if (isStill) 0.0 else leftToCatchUp(nowMs() - started.sinceMs)
        map.moveTo(started.gap.before(inView.cameraAbove(to, now, map.size), left))
        above = to
        return left == 0.0
    }

    private fun rest(covered: Double) {
        // With nothing closed, the same point stays in the middle through the sheet's next move.
        inView.closed?.let {
            inView.ghostAt = it.ghostAt
            letGo()
        }
        catchUp = null
        isLate = false
        isHandOn = false
        above = covered
        isMoving = false
        if (!hasMovedMap) return
        hasMovedMap = false
        map?.let { onRest(it.camera(), if (inView.isUnread) it.middleAbove(above) else null) }
    }
}
