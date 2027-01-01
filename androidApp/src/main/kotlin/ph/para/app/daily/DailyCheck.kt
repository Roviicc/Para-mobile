package ph.para.app.daily

import ph.para.shared.data.FareSource
import ph.para.shared.data.PublishedMapSource

/**
 * Brings the phone's copies of the routes and the fares up to date with no one watching, so that a
 * commuter who opens the app with no signal finds yesterday's and not last month's.
 *
 * The basemap's style is left alone: a new one names new tiles, and the ones on the phone would go
 * blank until they were seen again.
 */
class DailyCheck(
    private val map: PublishedMapSource,
    private val fares: FareSource,
) {
    /** Asks for both, whatever comes of either. False when one is worth asking for again today. */
    suspend fun run(): Boolean {
        val hasMap = map.refreshCopy()
        val hasFares = fares.refreshCopy()
        return hasMap && hasFares
    }
}
