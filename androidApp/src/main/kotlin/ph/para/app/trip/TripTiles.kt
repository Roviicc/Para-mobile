package ph.para.app.trip

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.cards.boundName
import ph.para.app.cards.transportMode
import ph.para.app.design.Icon
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.textStyle
import ph.para.shared.domain.TravelEstimate
import ph.para.shared.domain.TripCard
import ph.para.shared.domain.TripFare

private val Figure =
    textStyle(ParaTextSizes.lg, FontWeight.SemiBold, lineHeight = 26f)
        .copy(textAlign = TextAlign.Center)
private val Name =
    textStyle(ParaTextSizes.xs, color = ParaColors.textTertiary).copy(textAlign = TextAlign.Center)

/** A trip's fare, time, ride and length, two by two. */
@Composable
internal fun TripTiles(
    trip: TripCard,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        trip.bound?.let { bound ->
            TileRow { Tile(boundName(bound), stringResource(R.string.trip_bound)) }
        }
        val fare = trip.fare
        val estimate = trip.estimate
        if (fare != null || estimate != null) {
            TileRow {
                fare?.let { FareTile(it) }
                estimate?.let { TimeTile(it, hasNext = fare != null) }
            }
        }
        TileRow {
            trip.vehicle?.let {
                Tile(transportMode(it), stringResource(R.string.trip_mode))
            }
            val hasBefore = trip.vehicle != null
            Tile(trip.distance, stringResource(R.string.trip_distance), hasEdge = hasBefore)
        }
    }
}

@Composable
private fun TileRow(tiles: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .drawBehind {
                val foot = size.height
                drawLine(ParaColors.strokeSecondary, Offset(0f, foot), Offset(size.width, foot))
            },
        content = tiles,
    )
}

/** @param hasEdge a line on its left, between it and the tile before. */
@Composable
private fun RowScope.Tile(
    figure: String,
    name: String,
    modifier: Modifier = Modifier,
    hasEdge: Boolean = false,
    nameEnd: @Composable () -> Unit = {},
) {
    Column(
        modifier
            .weight(1f)
            .fillMaxHeight()
            .drawBehind {
                if (hasEdge) {
                    drawLine(ParaColors.strokeSecondary, Offset.Zero, Offset(0f, size.height))
                }
            }.semantics(mergeDescendants = true) {}
            .padding(horizontal = 8.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ParaText(figure, style = Figure)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ParaText(name, Modifier.weight(1f, fill = false), Name)
            nameEnd()
        }
    }
}

/** The fare. A tap turns it between the regular one and that of students, seniors and PWDs. */
@Composable
private fun RowScope.FareTile(fare: TripFare) {
    var isDiscounted by rememberSaveable { mutableStateOf(false) }
    when (fare) {
        TripFare.Free -> {
            Tile(stringResource(R.string.fare_free), stringResource(R.string.fare_regular))
        }

        is TripFare.Pesos -> {
            val kind = if (isDiscounted) R.string.fare_discounted else R.string.fare_regular
            val turn =
                stringResource(
                    if (isDiscounted) R.string.fare_show_regular else R.string.fare_show_discounted,
                )
            Tile(
                figure = if (isDiscounted) fare.fare.discounted else fare.fare.regular,
                name = stringResource(kind),
                modifier =
                    Modifier.clickable(onClickLabel = turn, role = Role.Button) {
                        isDiscounted = !isDiscounted
                    },
            ) {
                Icon(R.drawable.ic_reload, 16.dp, ParaColors.textTertiary)
            }
        }
    }
}

@Composable
private fun RowScope.TimeTile(
    estimate: TravelEstimate,
    hasNext: Boolean,
) {
    val (low, high) = estimate.low.toString() to estimate.high.toString()
    val spoken = stringResource(R.string.trip_time_spoken, low, high)
    Tile(
        stringResource(R.string.trip_time, low, high),
        stringResource(R.string.trip_time_name),
        // "25 - 55mins" is read out badly.
        Modifier.semantics { contentDescription = spoken },
        hasEdge = hasNext,
    )
}
