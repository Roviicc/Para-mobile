package ph.para.shared.parity

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import ph.para.shared.domain.Listing
import ph.para.shared.domain.ModePick
import ph.para.shared.domain.RouteCard
import ph.para.shared.domain.compassWay
import ph.para.shared.domain.directionEndHotspots
import ph.para.shared.domain.directionEnds
import ph.para.shared.domain.directionRowParts
import ph.para.shared.domain.directionsAtHotspots
import ph.para.shared.domain.hintuanCard
import ph.para.shared.domain.hotspotLabel
import ph.para.shared.domain.isDrawn
import ph.para.shared.domain.liveryOf
import ph.para.shared.domain.nameOnMap
import ph.para.shared.domain.otherDirection
import ph.para.shared.domain.passesModePicks
import ph.para.shared.domain.railBound
import ph.para.shared.domain.railLineOf
import ph.para.shared.domain.restingDirections
import ph.para.shared.domain.routeCards
import ph.para.shared.domain.sharingAnEnd
import ph.para.shared.domain.stationCode
import ph.para.shared.domain.stopsAnywhere
import ph.para.shared.domain.vehicleOf
import ph.para.shared.model.Direction
import ph.para.shared.model.Livery
import kotlin.test.Test

/** What cards and lists say of directions and hotspots. */
class CardParityTest {
    @Test
    fun everyDirectionReadsAsOnTheWebsite() =
        checkParity("directions.json", count = 172) { case ->
            val directions = case.map.published.directions
            val direction = case.map.direction(case.text("direction"))
            val ends = directionEnds(direction)
            val hotspots = directionEndHotspots(direction)
            val row = directionRowParts(direction)
            buildJsonObject {
                put("from", ends.from)
                put("to", ends.to)
                put("fromHotspot", hotspots.from)
                put("toHotspot", hotspots.to)
                putJsonObject("row") {
                    put("to", row.to)
                    put("via", row.via)
                }
                put("vehicle", vehicleOf(direction)?.label)
                put("livery", liveryOf(direction).onTheWebsite)
                put("bound", railBound(direction)?.name)
                put(
                    "modes",
                    texts(
                        ModePick.entries
                            .filter { passesModePicks(direction, setOf(it)) }
                            .map { it.name.lowercase() },
                    ),
                )
                put("isLoop", direction.route.isLoop)
                put("isDrawn", isDrawn(direction))
                put("stopsAnywhere", stopsAnywhere(direction))
                put("isTheWayBack", compassWay(case.point("near"))(direction, directions))
                put("otherDirection", otherDirection(directions, direction)?.id)
                put("sharingAnEnd", ids(sharingAnEnd(directions, direction)))
            }
        }

    @Test
    fun everyHintuanCardShowsWhatTheWebsiteCounts() =
        checkParity("hotspots.json", count = 694) { case ->
            val hotspot = case.map.hotspot(case.text("hotspot"))
            val card =
                hintuanCard(
                    hotspot,
                    case.map.published,
                    isWholePlace = case.flag("isWholePlace"),
                    isFlipped = case.flag("isFlipped"),
                )
            buildJsonObject {
                put("label", hotspotLabel(hotspot))
                put("nameOnMap", nameOnMap(hotspot))
                put(
                    "stationCode",
                    railLineOf(hotspot.line)?.let { stationCode(it, hotspotLabel(hotspot)) },
                )
                put(
                    "boxes",
                    JsonArray(
                        card.boxes.map {
                            buildJsonObject {
                                put("id", it.box.id)
                                put("label", it.label)
                            }
                        },
                    ),
                )
                put("isTheWayBack", card.isTheWayBack)
                put("cards", json(card.cards))
                put("switchTo", card.switchTo?.id)
            }
        }

    @Test
    fun everyListHoldsTheSameCardsInTheSameOrder() =
        checkParity("lists.json", count = 72, isAsked = { it.rule == "routeCards" }) { case ->
            val map = case.map.published
            val routesAt =
                case.textOrNull("hotspot")?.let { hotspotId ->
                    directionsAtHotspots(map.directions, map.links)(hotspotId).map { it.routeId }
                }
            val listed = map.directions.filter { routesAt == null || it.routeId in routesAt }
            val way = compassWay(case.point("near"))
            json(routeCards(listed, case.flag("isBack"), Listing.EveryLine, way))
        }

    @Test
    fun theIdleMapDrawsTheSameDirections() =
        checkParity("lists.json", count = 6, isAsked = { it.rule == "restingDirections" }) { case ->
            val way = compassWay(case.point("near"))
            ids(restingDirections(case.map.published.directions, way))
        }

    private fun json(cards: List<RouteCard>): JsonElement = JsonArray(cards.map(::json))

    private fun json(card: RouteCard): JsonObject =
        buildJsonObject {
            put("card", card.onTheWebsite)
            put("from", card.from)
            put("railway", card.railway?.label)
            put("livery", card.livery.onTheWebsite)
            put("vehicle", card.vehicle?.label)
            put("bound", card.bound?.name)
            put(
                "rows",
                JsonArray(
                    card.rows.map { row ->
                        buildJsonObject {
                            put("direction", row.direction.id)
                            put("to", row.to)
                            put("via", row.via)
                        }
                    },
                ),
            )
        }

    /** The website's key for a card, with its own words for the colours and the modes. */
    private val RouteCard.onTheWebsite: String
        get() {
            if (railway != null) return card
            val mode =
                rows
                    .first()
                    .direction.route.mode
            return card
                .replace("|${livery.name}", "|${livery.onTheWebsite}")
                .replace("|${mode.name}", "|${mode.inFile}")
        }

    private val Livery.onTheWebsite: String
        get() =
            when (this) {
                Livery.Jeep -> "jeep"
                Livery.UvExpress -> "uv-express"
                Livery.EJeep -> "ejeep"
                Livery.Bus -> "bus"
                Livery.LightRailWayOne -> "light-rail-way-one"
                Livery.LightRailWayTwo -> "light-rail-way-two"
                Livery.MetroRailWayThree -> "metro-rail-way-three"
                Livery.Ferry -> "ferry"
                Livery.EdsaCarousel -> "edsa-carousel"
            }

    private fun ids(directions: List<Direction>): JsonElement = texts(directions.map { it.id })

    private fun texts(all: List<String>): JsonElement = JsonArray(all.map(::JsonPrimitive))
}
