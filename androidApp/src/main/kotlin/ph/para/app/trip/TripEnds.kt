package ph.para.app.trip

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.cards.boundName
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaRadii
import ph.para.app.design.ParaShadows
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.RoundIconButton
import ph.para.app.design.surface
import ph.para.app.design.textStyle
import ph.para.shared.domain.TripCard

/** Where a trip starts and where it ends, with the button that turns it round. */
@Composable
internal fun TripEnds(
    trip: TripCard,
    onSwitch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .surface(RoundedCornerShape(ParaRadii.xl3), ParaColors.bgFill, ParaShadows.large),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Column(Modifier.fillMaxWidth()) {
            val loopName = trip.loopName
            if (loopName == null) {
                End(StopSignKind.Start, trip.from)
                Box(Modifier.fillMaxWidth().height(0.6.dp).background(ParaColors.strokeTertiary))
                End(StopSignKind.End, trip.to, trip.via)
            } else {
                End(StopSignKind.Loop, loopName)
            }
        }
        if (trip.hasOtherWay) {
            val bound = trip.otherBound?.let { boundName(it) }
            val way = bound ?: stringResource(R.string.vice_versa)
            RoundIconButton(
                stringResource(R.string.trip_turn_round, way),
                R.drawable.ic_switch_vertical,
                onSwitch,
                Modifier.padding(end = 12.dp),
                size = 40.dp,
                iconSize = 24.dp,
                isEnabled = trip.otherWay != null,
            )
        }
    }
}

@Composable
private fun End(
    kind: StopSignKind,
    place: String,
    via: String? = null,
) {
    Column(
        // Clear of the button between the two.
        Modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp, end = 60.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        StopSign(kind)
        ParaText(
            place,
            Modifier.semantics { heading() },
            textStyle(ParaTextSizes.xl, FontWeight.SemiBold),
        )
        via?.let { ParaText(stringResource(R.string.route_via, it)) }
    }
}
