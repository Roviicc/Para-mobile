package ph.para.app.map

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaShadows
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.surface
import ph.para.app.design.textStyle
import ph.para.app.walk.DrawnWalk
import ph.para.shared.domain.middleOf
import ph.para.shared.domain.walkMinutes
import kotlin.math.roundToInt

/** The walk's time at its middle, and the whole of it in words for TalkBack (walk-to-board.tsx). */
@Composable
internal fun BoxScope.WalkInWords(
    walk: DrawnWalk?,
    camera: CameraWatch,
) {
    val time = walk?.let { stringResource(R.string.walk_time, walkMinutes(it.metres)) }
    if (walk != null && time != null) {
        val middle = remember(walk) { middleOf(walk.line) }
        WalkTime(time, at = { camera.placeOf(middle)?.middle })
    }
    WalkAloud(
        words =
            when {
                // Once, with the time of the walk that stays.
                walk == null || time == null || !walk.hasLooked -> {
                    ""
                }

                else -> {
                    walk.ends.place
                        ?.let { stringResource(R.string.walk_to_board_at, time, it) }
                        ?: stringResource(R.string.walk_to_board_on_the_road, time)
                }
            },
    )
}

/** @param at where its middle is on the screen. Null while the map is not there. */
@Composable
private fun WalkTime(
    words: String,
    at: () -> Offset?,
) {
    ParaText(
        words,
        Modifier
            .layout { measurable, constraints ->
                // As wide as its words, also where it goes off the screen.
                val pill = measurable.measure(Constraints())
                layout(constraints.maxWidth, constraints.maxHeight) {
                    at()?.let {
                        pill.place(
                            x = (it.x - pill.width / 2f).roundToInt(),
                            y = (it.y - pill.height / 2f).roundToInt(),
                        )
                    }
                }
            }.surface(CircleShape, ParaColors.bgSurface, ParaShadows.sm)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        textStyle(ParaTextSizes.sm, FontWeight.Medium, ParaColors.contentPrimary),
    )
}

/** Always there, so that a walk that comes is said. */
@Composable
private fun BoxScope.WalkAloud(words: String) {
    // TalkBack passes over what has no size, and over what a card covers.
    Box(
        Modifier.align(Alignment.TopEnd).size(1.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = words
        },
    )
}
