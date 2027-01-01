package ph.para.shared.parity

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import ph.para.shared.domain.ModePick
import ph.para.shared.domain.NearWay
import ph.para.shared.domain.NearbyFrom
import ph.para.shared.domain.RideFare
import ph.para.shared.domain.RoutesNear
import ph.para.shared.domain.Track
import ph.para.shared.domain.boardingFrom
import ph.para.shared.domain.compassWay
import ph.para.shared.domain.directionEnds
import ph.para.shared.domain.distanceInWords
import ph.para.shared.domain.hasMovedEnough
import ph.para.shared.domain.hasMovedMapNow
import ph.para.shared.domain.hotspotLabel
import ph.para.shared.domain.loopTip
import ph.para.shared.domain.nearbyFrom
import ph.para.shared.domain.nearbyPoint
import ph.para.shared.domain.nearestPlace
import ph.para.shared.domain.passesModePicks
import ph.para.shared.domain.placesBoarding
import ph.para.shared.domain.roundedWalkM
import ph.para.shared.domain.walkMinutes
import ph.para.shared.model.CommuterWhere
import kotlin.test.Test

/** The routes near a point, and where a trip opened from them is boarded. */
class NearbyParityTest {
    private val fares = ParityFares.published
    private val routesNear =
        listOf(ParityMap.kept, ParityMap.madeUp).associateWith { RoutesNear(it.published) }

    @Test
    fun theSameRoutesAreNearEveryPoint() =
        checkNearby("routesNearby", count = 72) { case ->
            val names =
                case.input
                    .getValue("picks")
                    .jsonArray
                    .map { it.jsonPrimitive.content }
            val picks = ModePick.entries.filter { it.name.lowercase() in names }.toSet()
            val near =
                routesNear.getValue(case.map).at(
                    at = checkNotNull(case.point("at")),
                    isKept = { passesModePicks(it, picks) },
                    way = compassWay(case.point("commuterAt")),
                )
            JsonArray(
                near.map { route ->
                    buildJsonObject {
                        put("routeId", route.routeId)
                        put("ways", JsonArray(route.ways.map(::json)))
                    }
                },
            )
        }

    @Test
    fun everyTripIsBoardedInTheSamePlace() =
        checkParity("boarding.json", count = 279, isAsked = { it.rule == "fromYouBoard" }) { case ->
            val map = case.map.published
            val direction = case.map.fullLine(case.text("direction"))
            val start = checkNotNull(case.point("start"))
            val places =
                when (val opened = case.text("opened")) {
                    "list" -> {
                        val all = routesNear.getValue(case.map).boardingPlaces(direction.id)
                        listOfNotNull(nearestPlace(start, all)?.id)
                    }

                    "vice-versa" -> {
                        placesBoarding(direction, map)
                    }

                    else -> {
                        error("No trip is opened by $opened")
                    }
                }
            val board = boardingFrom(start, direction, map.hotspots, places)
            buildJsonObject {
                put("boarding", JsonArray(places.map(::JsonPrimitive)))
                put(
                    "board",
                    board?.let {
                        buildJsonObject {
                            put("place", it.place?.id)
                            put("at", json(it.at))
                            put("aheadM", Track(it.ahead).lengthM)
                            put("behindM", Track(it.behind).lengthM)
                        }
                    } ?: JsonNull,
                )
            }
        }

    @Test
    fun everyLoopLeavesFromTheSameRow() =
        checkParity("boarding.json", count = 5, isAsked = { it.rule == "loopTip" }) { case ->
            val where =
                (case.input.getValue("where") as? JsonObject)?.let {
                    CommuterWhere(
                        at = checkNotNull(pointOf(it.getValue("at"))),
                        accuracyM = it.getValue("accuracyM").jsonPrimitive.double,
                    )
                }
            JsonPrimitive(
                loopTip(
                    case.map.fullLine(case.text("direction")),
                    case.map.published,
                    where,
                    openedFrom = case.textOrNull("openedFrom")?.let(case.map::hotspot),
                ),
            )
        }

    @Test
    fun aWalkReadsTheSame() =
        checkNearby("words", count = 8) { case ->
            val metres = case.number("metres")
            buildJsonObject {
                put("roundedWalkM", roundedWalkM(metres))
                put("distanceInWords", distanceInWords(metres))
                put("walkMinutes", walkMinutes(metres))
            }
        }

    @Test
    fun theListIsMeasuredFromTheSamePoint() {
        checkNearby("hasMovedEnough", count = 5) {
            JsonPrimitive(hasMovedEnough(it.point("from"), it.point("to")))
        }
        checkNearby("nearbyFrom", count = 8) {
            val from =
                nearbyFrom(it.flag("hasFix"), it.flag("isOnCommuter"), it.flag("hasMovedMap"))
            json(from)
        }
        checkNearby("hasMovedMapNow", count = 8) {
            JsonPrimitive(
                hasMovedMapNow(
                    it.flag("wasOnCommuter"),
                    it.flag("isOnCommuter"),
                    it.flag("hasMovedMap"),
                ),
            )
        }
        checkNearby("nearbyPoint", count = 12) { case ->
            val live = NearbyFrom.entries.find { json(it) == case.input.getValue("live") }
            val point = nearbyPoint(live, case.point("commuterAt"), case.point("middleAt"))
            buildJsonObject {
                put("from", json(point.from))
                put("at", point.at?.let(::json) ?: JsonNull)
            }
        }
    }

    private fun json(from: NearbyFrom?): JsonElement = JsonPrimitive(from?.name?.lowercase())

    private fun json(way: NearWay): JsonObject =
        buildJsonObject {
            val from = hotspotLabel(way.board)
            val to = directionEnds(way.direction).to
            put("direction", way.direction.id)
            put("board", way.board.id)
            put("place", way.place?.id)
            put("distanceM", way.distanceM)
            put("rideM", way.rideM)
            val fare = fares.ofRide(way.direction, way.rideM, from, to, FARE_DATE)
            put("fare", (fare as? RideFare.Pesos)?.fare?.regular)
        }

    private fun checkNearby(
        rule: String,
        count: Int,
        answer: (ParityCase) -> JsonElement,
    ) = checkParity("nearby.json", count, isAsked = { it.rule == rule }, answer = answer)
}
