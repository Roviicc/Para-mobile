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

private const val NANOS_PER_MS = 1_000_000.0

/** A trip's marks pop onto the map as it opens. With no animations they are there at once. */
@Composable
internal fun PoppingMarks(
    style: Style,
    marks: List<TripMark>,
) {
    val isStill = LocalIsStill.current
    // The same places a little moved, as the whole line comes, are no new marks.
    LaunchedEffect(style, marks.map { it.words }) {
        if (isStill || marks.isEmpty()) {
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
        val tracks =
            withContext(Dispatchers.Default) {
                lit.zip(chevronTracks(lit.map { it.line })) { route, track ->
                    track?.let { route.look to it }
                }
            }.filterNotNull()
        val flow = ChevronFlow()
        var drawnFor: ChevronView? = null

        fun draw(view: ChevronView) {
            val wide = view.widened()
            val flowedMs = flow.flowedMs.takeUnless { isStill }
            style.showChevrons(
                tracks.flatMap { (look, track) ->
                    track.chevronsIn(wide, flowedMs).map { look to it }
                },
            )
            drawnFor = wide
        }
        draw(camera.view.filterNotNull().first())
        if (tracks.isEmpty()) return@LaunchedEffect
        launch {
            camera.view.filterNotNull().collect { view ->
                if (drawnFor?.holds(view) != true) {
                    draw(view)
                    passStep()
                }
            }
        }
        while (!isStill) {
            flow.start()
            do {
                val gapMs = passStep()
                camera.isMoving.first { !it }
                val flowsOn = flow.step(gapMs)
                camera.view.value?.let(::draw)
            } while (flowsOn)
            camera.touches.first()
        }
    }
}

/** Waits for the frame after a step's time has passed, and returns how long that was. */
private suspend fun passStep(): Double {
    val from = withFrameNanos { it }
    var passed: Double
    do {
        passed = (withFrameNanos { it } - from) / NANOS_PER_MS
    } while (passed < FLOW_STEP_MS)
    return passed
}
