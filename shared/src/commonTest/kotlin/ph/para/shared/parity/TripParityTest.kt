package ph.para.shared.parity

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import ph.para.shared.data.readLineFile
import ph.para.shared.domain.Fares
import ph.para.shared.domain.RideEnd
import ph.para.shared.domain.TimelineRow
import ph.para.shared.domain.Track
import ph.para.shared.domain.Trip
import ph.para.shared.domain.estimateTravel
import ph.para.shared.domain.passStretches
import ph.para.shared.domain.publishedStretches
import ph.para.shared.domain.vehicleOf
import ph.para.shared.domain.withLineFile
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.LngLat
import kotlin.test.Test

/** The day the website priced the cases on. */
internal const val FARE_DATE = "2026-12-31"

class TripParityTest {
    private val fares = Fares()

    @Test
    fun everyTripHasTheSameTimelineLengthFareAndStretches() =
        checkParity("timelines.json", count = 150) { case ->
            val id = case.text("direction")
            val direction =
                if (case.text("line") == "full") case.map.fullLine(id) else case.map.direction(id)
            val hotspots = case.map.published.hotspots
            json(Trip(direction, case.map.published, case.textOrNull("tip")), hotspots)
        }

    @Test
    fun everyRideIsAsLongAndLeavesOutTheSameRows() =
        checkParity("rides.json", count = 379, isAsked = { it.rule == "ride" }) { case ->
            json(tripOf(case), startId = case.textOrNull("start"), end = endOf(case.text("end")))
        }

    @Test
    fun everyRowHasItsDotInTheSamePlace() =
        checkParity("rides.json", count = 74, isAsked = { it.rule == "rowStops" }) { case ->
            val trip = Trip(case.map.fullLine(case.text("direction")), case.map.published)
            JsonArray(
                trip.rowStops.map { stop ->
                    buildJsonObject {
                        put("id", stop.id)
                        put("at", json(stop.at))
                    }
                },
            )
        }

    @Test
    fun aLineFilesStretchesAreUsedOnlyAgainstTheirOwnBoxes() =
        checkParity(
            "reader.json",
            count = 4,
            isAsked = { it.rule == "publishedStretches" },
        ) { case ->
            val file = readLineFile(case.input.getValue("file").jsonObject, "jeep-out")
            val hotspots = moved(case.map.published.hotspots, case.input.getValue("boxMoved"))
            val direction = withLineFile(case.map.direction("jeep-out"), file)
            buildJsonObject { put("canUse", publishedStretches(direction, hotspots) != null) }
        }

    private fun tripOf(case: ParityCase): Trip =
        Trip(case.map.fullLine(case.text("direction")), case.map.published, case.textOrNull("tip"))

    private fun endOf(end: String): RideEnd =
        when (end) {
            "from" -> RideEnd.From
            "to" -> RideEnd.To
            else -> RideEnd.Row(end)
        }

    private fun json(
        trip: Trip,
        hotspots: List<Hotspot>,
    ): JsonObject {
        val direction = trip.direction
        val timeline = trip.timeline
        return buildJsonObject {
            put("from", timeline.from?.let(::json) ?: JsonNull)
            put("to", timeline.to?.let(::json) ?: JsonNull)
            put("before", JsonArray(timeline.before.map(::json)))
            put("between", JsonArray(timeline.between.map(::json)))
            put("after", JsonArray(timeline.after.map(::json)))
            putJsonObject("span") {
                put("fromM", trip.span.fromM)
                put("toM", trip.span.toM)
                put("lineM", trip.lineM)
            }
            put("metres", trip.metres)
            put("fare", fareOf(direction, trip.metres, timeline.from, timeline.to))
            put("minutes", minutesOf(trip))
            putJsonObject("stretches") {
                val stretches = passStretches(direction, hotspots)
                put("isFromFile", publishedStretches(direction, hotspots) != null)
                put("metres", JsonArray(stretches.map { JsonPrimitive(Track(it).lengthM) }))
            }
        }
    }

    private fun json(
        trip: Trip,
        startId: String?,
        end: RideEnd,
    ): JsonElement {
        val ride = trip.ride(startId, end) ?: return JsonNull
        val rows = trip.timeline.rows
        val start = if (startId == null) trip.timeline.from else rows.find { it.id == startId }
        val endRow =
            when (end) {
                is RideEnd.Row -> rows.find { it.id == end.id }
                RideEnd.From -> trip.timeline.from
                RideEnd.To -> trip.timeline.to
            }
        return buildJsonObject {
            put("metres", ride.metres)
            put("from", json(ride.from))
            put("at", json(ride.at))
            put("isBackwards", ride.isBackwards)
            put("fare", fareOf(trip.direction, ride.metres, start, endRow))
            put("rowsOutside", JsonArray(trip.rowsOutside(startId, end).map(::JsonPrimitive)))
        }
    }

    private fun json(row: TimelineRow): JsonObject =
        buildJsonObject {
            put("id", row.id)
            put("label", row.label)
            put("kind", row.kind.name.lowercase())
        }

    private fun fareOf(
        direction: Direction,
        metres: Double,
        from: TimelineRow?,
        to: TimelineRow?,
    ): JsonElement = json(fares.ofRide(direction, metres, from?.label, to?.label, FARE_DATE))

    private fun minutesOf(trip: Trip): JsonElement {
        val vehicle = vehicleOf(trip.direction) ?: return JsonNull
        val minutes = estimateTravel(vehicle, trip.metres, stops = trip.timeline.between.size)
        return buildJsonObject {
            put("low", minutes.low)
            put("high", minutes.high)
        }
    }

    /** The hotspots, with one box moved by so many degrees when the case says so. */
    private fun moved(
        hotspots: List<Hotspot>,
        boxMoved: JsonElement,
    ): List<Hotspot> {
        val move = boxMoved as? JsonObject ?: return hotspots
        val id = move.getValue("hotspot").jsonPrimitive.content
        val (lng, lat) = move.getValue("by").jsonArray.map { it.jsonPrimitive.double }
        return hotspots.map { hotspot ->
            if (hotspot.id != id) {
                hotspot
            } else {
                val area = hotspot.area.orEmpty()
                hotspot.copy(
                    area =
                        area.map { ring ->
                            ring.map { LngLat(it.lng + lng, it.lat + lat) }
                        },
                )
            }
        }
    }
}
