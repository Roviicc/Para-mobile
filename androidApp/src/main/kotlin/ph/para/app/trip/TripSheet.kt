package ph.para.app.trip

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.textStyle
import ph.para.shared.domain.LineNote
import ph.para.shared.domain.TripCard
import ph.para.shared.model.Direction

/**
 * A direction opened: its ends, what the ride is, and every place on the way.
 *
 * @param signboards the file names of its signboard pictures, in order.
 */
@Composable
internal fun TripBody(
    trip: TripCard,
    signboards: List<String>,
    isDiscounted: Boolean,
    scrolled: ScrollState,
    listEnd: PaddingValues,
    onDiscounted: (Boolean) -> Unit,
    onSwitch: () -> Unit,
    onOther: (Direction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(ParaColors.bgSurface)
            .verticalScroll(scrolled)
            .padding(listEnd),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TripEnds(trip, onSwitch, Modifier.padding(horizontal = 12.dp))
        MoreRoutes(trip.from, trip.others, onOther)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 20.dp)) {
            if (signboards.isNotEmpty()) {
                SignboardCard(
                    signboards,
                    // A loop goes round, not to a place.
                    to = trip.to.takeIf { trip.loopName == null },
                    via = trip.via,
                    // With the tiles' own 16, the website's 20 under the card.
                    Modifier.padding(bottom = 4.dp),
                )
            }
            TripTiles(trip, isDiscounted, onDiscounted)
        }
        Column(
            Modifier.fillMaxWidth().padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TripTimeline(trip)
            trip.note?.let { note ->
                ParaText(
                    noteWords(note),
                    Modifier.padding(horizontal = 16.dp),
                    textStyle(ParaTextSizes.sm, color = ParaColors.textTertiary),
                )
            }
        }
    }
}

@Composable
private fun noteWords(note: LineNote): String =
    when (note) {
        LineNote.FerryHours -> stringResource(R.string.trip_ferry_hours)
    }
