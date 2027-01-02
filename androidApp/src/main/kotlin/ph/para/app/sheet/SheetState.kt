package ph.para.app.sheet

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ph.para.app.design.ParaMotion
import kotlin.math.max

private const val UNMEASURED = -1f

/**
 * A sheet let go says where it will rest this many frames into its glide. What the screen does for
 * that, such as the room it leaves the map, would else hold up the glide's first frames, and the
 * sheet would seem to stop as the finger lifts.
 */
private const val FRAMES_BEFORE_REST = 2

/**
 * Where a sheet stands. It rests where it was left, and follows a finger between its heights.
 *
 * @param hasTwoRests rests whole or at Low, and never between.
 */
@Stable
internal class SheetState(
    opensAt: SheetRest,
    val hasTwoRests: Boolean = false,
) {
    var rest: SheetRest by mutableStateOf(opensAt)
        private set

    /** Told at once as it moves, for what has to move in the same frame, and as it comes to rest. */
    var onMove: () -> Unit = {}

    private var stands by mutableFloatStateOf(UNMEASURED)
    private var shown: Float
        get() = stands
        set(value) {
            stands = value
            onMove()
        }
    private var mapDp by mutableFloatStateOf(0f)
    private var heights by mutableStateOf(SheetHeights(0f, 0f))
    private var glide: Job? = null

    /** At full height it covers the whole screen. A short card's top never comes so high. */
    private var comesToTheTop by mutableStateOf(false)

    /** Where a sheet let go is on its way to, until the screen is told. */
    private var owed: SheetRest? = null

    /** A finger came down on it mid-throw, and nothing has moved it on since. */
    var isCaught = false
        private set

    /** A finger has it, and has not let it go. None has a sheet that left the screen. */
    var isHeld = false

    /** On its way to a rest by itself. */
    val isGliding: Boolean
        get() = glide?.isActive == true

    /** Carried on by a throw. A finger that comes down on it then stops it. */
    var isCoasting = false
        private set

    /** Where a finger brings it to an end, for the hand to feel. */
    val ends = SheetEnds()

    /** Whether it has been told how tall it is. It stands nowhere before that. */
    val isMeasured: Boolean
        get() = shown != UNMEASURED

    /** How much of it shows now, in dp, as it is dragged or glides. */
    val shownDp: Float
        get() = shown.coerceAtLeast(0f)

    /** How much of it shows once it rests, in dp. */
    val restingDp: Float
        get() = rest.shownDp(mapDp, heights)

    /** How much of it is below the screen once it rests, in dp. None while a finger has it full. */
    val hiddenDp: Float
        get() = if (isFull) 0f else (heights.full - restingDp).coerceAtLeast(0f)

    /** It stands where it rests, and is not about to go elsewhere. */
    val isAtRest: Boolean
        get() = !isHeld && !isGliding && shown == restingDp

    val isFull: Boolean
        get() = shown >= heights.full

    /** How far its top is below the screen's, in dp. Null for one that never comes up to that. */
    val topDp: Float?
        get() = if (comesToTheTop) heights.full - shown else null

    /**
     * Told how tall the map is, and what the sheet holds. The first time it stands there at once.
     *
     * @param aboveDp how much higher than the map it goes, for one that goes to the screen's top.
     *   Null for one that stops under the status bar.
     */
    fun measure(
        mapDp: Float,
        contentDp: Float?,
        aboveDp: Float? = null,
    ) {
        this.mapDp = mapDp
        heights = sheetHeights(mapDp, contentDp, aboveDp ?: 0f)
        comesToTheTop = aboveDp != null && heights.full >= mapDp
        // One before it may have stood higher than this one goes.
        if (shown > max(mapDp, heights.full)) shown = heights.full
        if (shown == UNMEASURED) shown = restingDp
    }

    /**
     * Stands where another sheet stood, to glide from there once it is measured.
     *
     * @param to where it goes. Null for where it was left.
     */
    fun comeFrom(
        shownDp: Float,
        to: SheetRest? = null,
    ) {
        hold()
        if (to != null) rest = to
        shown = shownDp
    }

    /** A finger stops it where it is. */
    fun catch() {
        hold()
        isCaught = true
        isHeld = true
    }

    /** Stops it where it is, and says where it was going until something else is said. */
    fun hold() {
        payOwed()
        glide?.cancel()
        glide = null
        isCoasting = false
    }

    private fun payOwed() {
        owed?.let { rest = it }
        owed = null
    }

    /** Follows a finger up by so many dp, or down. Returns how far it went before its end. */
    fun dragBy(upDp: Float): Float {
        hold()
        isHeld = true
        val from = shown
        shown = (from + upDp).coerceIn(heights.low, heights.full)
        ends.onMove(from, shown, heights)
        return shown - from
    }

    /**
     * @param onLanding told where it goes, as it sets out.
     * @return whether it got there, and was not caught on the way.
     */
    suspend fun letGo(
        release: Release,
        onLanding: (Landing) -> Unit = {},
    ): Boolean {
        val landing =
            if (hasTwoRests) {
                Landing(twoRestsAfter(shown, release.velocity, heights))
            } else {
                landingAfter(shown, release, mapDp, heights)
            }
        hold()
        val from = shown
        owed = landing.rest
        onLanding(landing)
        val hasArrived =
            try {
                glideTo(landing.rest.shownDp(mapDp, heights), landing.coast) { frame ->
                    if (frame == FRAMES_BEFORE_REST) payOwed()
                }
            } finally {
                payOwed()
            }
        if (hasArrived) ends.onMove(from, shown, heights)
        onMove()
        return hasArrived
    }

    suspend fun step() = goTo(stepFrom(rest, mapDp, heights, hasTwoRests))

    /** @param rest null for the one it has, or is on its way to. */
    suspend fun goTo(rest: SheetRest? = null) {
        hold()
        if (rest != null) this.rest = rest
        ends.goTo(this.rest)
        glideTo(restingDp)
        onMove()
    }

    /** @return whether it got there, and was not caught on the way. */
    private suspend fun glideTo(
        toDp: Float,
        coast: Coast? = null,
        onFrame: (Int) -> Unit = {},
    ): Boolean =
        coroutineScope {
            glide?.cancel()
            isCaught = false
            isHeld = false
            if (shown == toDp) return@coroutineScope true
            isCoasting = coast != null
            val spec =
                tween<Float>(
                    coast?.ms ?: ParaMotion.SHEET_MS,
                    easing = coast?.easing ?: ParaMotion.enter,
                )
            var frame = 0
            val own =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    try {
                        animate(shown, toDp, animationSpec = spec) { value, _ ->
                            shown = value
                            onFrame(++frame)
                        }
                    } finally {
                        // Another glide that took over says for itself.
                        if (glide == null || glide == coroutineContext[Job]) isCoasting = false
                    }
                }
            glide = own
            own.join()
            !own.isCancelled
        }
}

@Composable
internal fun rememberSheetState(
    opensAt: SheetRest,
    hasTwoRests: Boolean = false,
): SheetState {
    val saver =
        Saver<SheetState, Float>({ it.rest.toSaved() }, { SheetState(restOf(it), hasTwoRests) })
    return rememberSaveable(saver = saver) { SheetState(opensAt, hasTwoRests) }
}

private const val SAVED_LOW = 0f
private const val SAVED_FULL = 1f

private fun SheetRest.toSaved(): Float =
    when (this) {
        SheetRest.Low -> SAVED_LOW
        SheetRest.Full -> SAVED_FULL
        is SheetRest.Share -> ofMap
    }

private fun restOf(saved: Float): SheetRest =
    when (saved) {
        SAVED_LOW -> SheetRest.Low
        SAVED_FULL -> SheetRest.Full
        else -> SheetRest.Share(saved)
    }
