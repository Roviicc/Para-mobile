package ph.para.app.usage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import ph.para.app.screen.Opened
import ph.para.app.trip.OpenTrip

/**
 * Tells the usage counts when a card's own content is up. It draws nothing.
 *
 * @param trip null until the open trip is worked out.
 */
@Composable
internal fun CardWatch(
    opened: Opened,
    trip: OpenTrip?,
    trips: TripWatch,
    lists: RouteListWatch,
) {
    val drawn = trip?.direction?.id
    DisposableEffect(trips, drawn) {
        trips.onDrawn(drawn != null)
        onDispose { trips.onDrawn(false) }
    }
    val hasRoutes = opened.listed.isNotEmpty()
    DisposableEffect(lists, opened.destination, hasRoutes) {
        if (hasRoutes) lists.onShow()
        onDispose { lists.onHide() }
    }
}
