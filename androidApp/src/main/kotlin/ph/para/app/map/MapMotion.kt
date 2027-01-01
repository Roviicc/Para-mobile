package ph.para.app.map

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.maps.Style
import ph.para.app.design.LocalIsStill
import kotlin.math.abs

private const val NANOS_PER_MS = 1_000_000.0
private const val EARLY_MS = 4.0

/** A trip's marks pop onto the map as it opens. With no animations they are there at once. */
@Composable
internal fun PoppingMarks(
    style: Style,
    markedTrip: String?,
) {
    val isStill = LocalIsStill.current
    // By the trip: its marks may move a little as its whole line comes, and are no new ones.
    LaunchedEffect(style, markedTrip) {
        if (isStill || markedTrip == null) {
            style.showTripMarksPopping(POPPED_MS)
        } else {
            style.showTripMarksPopping(0f)
            val spec = tween<Float>(POPPED_MS.toInt(), easing = LinearEasing)
            animate(0f, POPPED_MS, animationSpec = spec) { ms, _ -> style.showTripMarksPopping(ms) }
        }
    }
}

/**
 * The chevrons of the lit lines, which flow for a while once a route lights up, and again when a
 * finger comes to the map. They wait while the map moves, and stand still with no animations.
 */
@Composable
internal fun FlowingChevrons(
    style: Style,
    lit: List<LitRoute>,
    camera: CameraWatch,
) {
    val isStill = LocalIsStill.current
    LaunchedEffect(style, lit, isStill) {
        // The ones of the lines before don't wait for these to be worked out.
        style.showChevrons(emptyList())
        val tracks = withContext(Dispatchers.Default) { tracksOf(lit) }
        if (tracks.isEmpty()) return@LaunchedEffect
        val flow = ChevronFlow()
        val drawing = ChevronDrawing(style, tracks, flow.takeUnless { isStill })
        drawing.draw(camera.view.filterNotNull().first())
        launch {
            val steps = Steps()
            camera.view.filterNotNull().collect { view ->
                if (drawing.onMove(view)) {
                    steps.restart()
                    steps.next()
                }
            }
        }
        while (!isStill) {
            val flowed = flow.flowed(camera) { drawing.draw(it) }
            when (flowed) {
                Flowed.On, Flowed.ForItsWhile -> camera.touches.first()

                // Another view may cost less. The same one, moved about, would not.
                Flowed.TooSlowly -> camera.isZoomedFrom(camera.view.value?.zoom)
            }
        }
    }
}

private fun tracksOf(lit: List<LitRoute>): List<Pair<LineLook, ChevronTrack>> =
    lit
        .zip(chevronTracks(lit.map { it.line })) { route, track -> track?.let { route.look to it } }
        .filterNotNull()

/** One while of flowing, drawn step by step. It waits while the map moves. */
private suspend fun ChevronFlow.flowed(
    camera: CameraWatch,
    draw: (ChevronView) -> Unit,
): Flowed {
    start()
    val steps = Steps()
    while (true) {
        val gapMs = steps.next()
        if (camera.isMoving.value) {
            camera.isMoving.first { !it }
            // The time it moved was no step, and no late one either.
            steps.restart()
            continue
        }
        val flowed = step(gapMs)
        camera.view.value?.let(draw)
        if (flowed != Flowed.On) return flowed
    }
}

private suspend fun CameraWatch.isZoomedFrom(zoom: Double?) {
    view.filterNotNull().first { zoom == null || abs(it.zoom - zoom) >= 1 }
}

/** Draws the chevrons of some lines where they are in the flow, or still where there is none. */
private class ChevronDrawing(
    private val style: Style,
    private val tracks: List<Pair<LineLook, ChevronTrack>>,
    private val flow: ChevronFlow?,
) {
    private var held: ChevronView? = null

    fun draw(view: ChevronView) {
        held = view
        style.showChevrons(
            tracks.flatMap { (look, track) ->
                track.chevronsIn(view, flow?.flowedMs).map { look to it }
            },
        )
    }

    /** A pan finds them a screen wider each way, and so seldom has any drawn. */
    fun onMove(view: ChevronView): Boolean {
        val last = held
        if (last?.holds(view) == true) return false
        draw(if (last?.zoom == view.zoom) view.widened() else view)
        return true
    }
}

/** Waits from one step to the next. A step that came late leaves the next its own time. */
private class Steps {
    private var last: Long? = null

    fun restart() {
        last = null
    }

    /** Returns once a step's time has passed since the last one, and how long it was. */
    suspend fun next(): Double {
        val from = last ?: withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val passedMs = (now - from) / NANOS_PER_MS
            // Half a frame early is nearer than half a frame late.
            if (passedMs >= FLOW_STEP_MS - EARLY_MS) {
                last = now
                return passedMs
            }
        }
    }
}
