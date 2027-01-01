package ph.para.app.trip

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.cards.Badge
import ph.para.app.cards.lookOf
import ph.para.app.cards.railOf
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.textStyle
import ph.para.shared.domain.TripCard
import ph.para.shared.model.Livery

/** One place on a trip's line. */
private class Stop(
    val name: String,
    /** Said before its name, for a place the line passes outside the trip. */
    val beyond: Int? = null,
    val sign: StopSignKind? = null,
    val code: String? = null,
)

/** Every place a trip passes, in the order it passes them, on a rail in its colour. */
@Composable
internal fun TripTimeline(
    trip: TripCard,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        ParaText(
            stringResource(
                when (trip.livery) {
                    Livery.LightRailWayOne,
                    Livery.LightRailWayTwo,
                    Livery.MetroRailWayThree,
                    -> R.string.trip_stations

                    Livery.Jeep,
                    Livery.UvExpress,
                    Livery.EJeep,
                    Livery.Bus,
                    Livery.Ferry,
                    Livery.EdsaCarousel,
                    -> R.string.trip_stops
                },
            ),
            Modifier.padding(horizontal = 16.dp).semantics { heading() },
            textStyle(ParaTextSizes.xl, FontWeight.Bold),
        )
        val stops = stopsOf(trip)
        stops.forEachIndexed { at, stop ->
            StopRow(stop, trip.livery, isFirst = at == 0, isLast = at == stops.lastIndex)
        }
    }
}

private fun stopsOf(trip: TripCard): List<Stop> {
    val timeline = trip.timeline
    val start = Stop(trip.from, sign = StopSignKind.Start, code = trip.fromCode)
    val end = Stop(trip.to, sign = StopSignKind.End, code = trip.toCode)
    return timeline.before.map { Stop(it.label, R.string.trip_before_start) } + start +
        timeline.between.map { Stop(it.label) } + end +
        timeline.after.map { Stop(it.label, R.string.trip_past_end) }
}

@Composable
private fun StopRow(
    stop: Stop,
    livery: Livery,
    isFirst: Boolean,
    isLast: Boolean,
) {
    val rail = railOf(livery)
    Row(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .drawBehind { rail(rail, isFirst, isLast) }
            .padding(start = 48.dp, end = 16.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    val foot = size.height
                    drawLine(ParaColors.strokeSecondary, Offset(0f, foot), Offset(size.width, foot))
                }.padding(top = 10.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val spoken = stop.beyond?.let { stringResource(it, stop.name) } ?: stop.name
            ParaText(
                stop.name,
                Modifier.semantics {
                    contentDescription = spoken
                },
                textStyle(ParaTextSizes.baseLower, FontWeight.SemiBold),
            )
            if (stop.sign != null || stop.code != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    stop.sign?.let { StopSign(it) }
                    stop.code?.let { Badge(it, lookOf(livery)) }
                }
            }
        }
    }
}

/** The rail 16 in and 24 wide, its dot level with the name, and its end round where it stops. */
private fun DrawScope.rail(
    color: Color,
    isFirst: Boolean,
    isLast: Boolean,
) {
    val width = 24.dp.toPx()
    val left = 16.dp.toPx()
    val middle = Offset(left + width / 2, 10.dp.toPx() + width / 2)
    val top = if (isFirst) middle.y - width / 2 else 0f
    val bottom = if (isLast) middle.y + width / 2 else size.height
    val round = CornerRadius(width / 2)
    drawRoundRect(color, Offset(left, top), Size(width, bottom - top), round)
    // Square where it runs on into the next row.
    if (!isFirst) drawRect(color, Offset(left, 0f), Size(width, middle.y))
    if (!isLast) drawRect(color, Offset(left, middle.y), Size(width, size.height - middle.y))
    val isAnEnd = isFirst || isLast
    drawCircle(ParaColors.textOnFill, (if (isAnEnd) 10.dp else 6.dp).toPx(), middle)
    if (isAnEnd) drawCircle(color, 6.dp.toPx(), middle)
}
