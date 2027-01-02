package ph.para.app.controls

import ph.para.app.location.LocationState
import ph.para.app.location.MapFollow

/** What the "Where am I" button shows: whether the phone knows, and where the map is with them. */
internal enum class LocateLook { Off, Away, Following, Turning }

internal fun locateLook(
    state: LocationState,
    follow: MapFollow,
): LocateLook =
    if (state is LocationState.At) {
        when (follow) {
            MapFollow.Away -> LocateLook.Away
            MapFollow.NorthUp -> LocateLook.Following
            MapFollow.Facing -> LocateLook.Turning
        }
    } else {
        LocateLook.Off
    }
