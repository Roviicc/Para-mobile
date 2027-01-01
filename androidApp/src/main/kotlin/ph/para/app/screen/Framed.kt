package ph.para.app.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ph.para.app.map.Framing
import ph.para.app.map.MapContents
import ph.para.app.trip.OpenTrip
import ph.para.shared.model.Hotspot
import ph.para.shared.model.LngLat

/** What is brought into sight whole when it is asked for: the open trip, or what is round a place. */
internal fun MapContents.framedBy(
    framing: Framing,
    trip: OpenTrip?,
    opened: Opened,
): MapContents {
    val place = opened.place?.hotspot
    return copy(
        frame = trip?.line ?: place?.let(::around).orEmpty(),
        framed = framing.asked,
        isFrameWhole = framing.isWhole,
        isFrameFlownTo = trip == null,
    )
}

/** A place found by a search may be anywhere, so the map goes to it. */
@Composable
internal fun FramePlace(
    opened: Opened,
    framing: Framing,
) {
    // Kept when the phone is turned and while a route is open over the place, so it goes there once.
    var wentTo by rememberSaveable { mutableStateOf<String?>(null) }
    val placeId = opened.place?.hotspot?.id
    LaunchedEffect(placeId, opened.isAnything) {
        if (placeId != null && placeId != wentTo) framing.ask()
        if (placeId != null || !opened.isAnything) wentTo = placeId
    }
}

/** About 500 m to each side of a place: near enough to see its boxes and the roads to them. */
private const val AROUND_DEGREES = 0.0045

private fun around(place: Hotspot): List<LngLat> =
    listOf(-AROUND_DEGREES, AROUND_DEGREES).map {
        LngLat(lng = place.point.lng + it, lat = place.point.lat + it)
    }
