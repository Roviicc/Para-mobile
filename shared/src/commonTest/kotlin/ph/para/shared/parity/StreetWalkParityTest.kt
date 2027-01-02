package ph.para.shared.parity

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import ph.para.shared.domain.StraightReason
import ph.para.shared.domain.haversine
import ph.para.shared.domain.streetWalk
import ph.para.shared.domain.streetsAround
import ph.para.shared.model.LngLat
import ph.para.shared.model.WalkWay
import ph.para.shared.model.WayFacts
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.sinh
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Walks over four real tiles of Manila, each against the one the website's own code finds. The core
 * is given the streets as MapLibre hands them to a phone's app: with no word of their tile.
 */
class StreetWalkParityTest {
    private val file = Json.parseToJsonElement(readFixture("street-walks.json")).jsonObject
    private val loaded = file.getValue("tiles").jsonArray.flatMap { waysOf(it.jsonObject) }
    private val walks = file.getValue("walks").jsonArray.map { it.jsonObject }

    @Test
    fun eachWalkIsTheOneTheWebsiteFinds() {
        assertEquals(87, walks.size)
        val wrong =
            walks.mapNotNull { case ->
                val (start, end) = pointOf(case.getValue("start")) to pointOf(case.getValue("end"))
                val walk = streetWalk(start, end, streetsAround(start, end, loaded))
                val line = case.getValue("line").jsonArray.map(::pointOf)
                val isSame =
                    walk.straightBecause == reasonOf(case.getValue("straightBecause")) &&
                        abs(walk.metres - case.number("metres")) < SAME_M &&
                        walk.line.size == line.size &&
                        walk.line.zip(line).all { (ours, theirs) ->
                            haversine(ours, theirs) < SAME_M
                        }
                if (isSame) null else "${case["id"]}: $walk, ${walk.metres} m"
            }
        assertTrue(wrong.isEmpty(), "${wrong.size} differ:\n${wrong.joinToString("\n")}")
    }

    /** EDSA is a trunk road there, so the Araneta-Cubao footbridge is the only way over it. */
    @Test
    fun withNoFootbridgeThereIsNoWalkAcrossEdsa() {
        val (start, end) = LngLat(121.05, 14.62) to LngLat(121.053, 14.6196)
        val streets = streetsAround(start, end, loaded)
        assertNull(streetWalk(start, end, streets).straightBecause)
        val onTheGround =
            streets.filterNot { (_, facts) ->
                facts.wayClass == "path" && ((facts.layer ?: 0) >= 1 || facts.brunnel == "bridge")
            }
        assertEquals(StraightReason.NoPath, streetWalk(start, end, onTheGround).straightBecause)
    }

    private fun JsonObject.number(name: String) = getValue(name).jsonPrimitive.double

    private fun pointOf(element: JsonElement): LngLat {
        val (lng, lat) = element.jsonArray.map { it.jsonPrimitive.double }
        return LngLat(lng, lat)
    }

    private fun reasonOf(element: JsonElement): StraightReason? =
        when (element.takeUnless { it is JsonNull }?.jsonPrimitive?.content) {
            null -> null
            "no-streets" -> StraightReason.NoStreets
            "far-from-streets" -> StraightReason.FarFromStreets
            "no-path" -> StraightReason.NoPath
            "detour" -> StraightReason.Detour
            else -> error("The website has a reason this test doesn't know: $element")
        }

    private fun waysOf(tile: JsonObject): List<WalkWay> {
        val across = 1 shl tile.getValue("z").jsonPrimitive.int
        val extent = tile.number("extent")

        fun pointAt(
            x: Int,
            y: Int,
        ) = LngLat(
            lng = (tile.number("x") + x / extent) / across * 360 - 180,
            lat = atan(sinh(PI - 2 * PI * (tile.number("y") + y / extent) / across)) * 180 / PI,
        )
        return tile.getValue("features").jsonArray.map { element ->
            val feature = element.jsonObject
            WalkWay(
                lines =
                    feature.getValue("g").jsonArray.map { line ->
                        line.jsonArray.map { it.jsonPrimitive.int }.chunked(2) { (x, y) ->
                            pointAt(x, y)
                        }
                    },
                facts = factsOf(feature.getValue("p").jsonObject),
            )
        }
    }

    private fun factsOf(said: JsonObject) =
        WayFacts(
            wayClass = said["class"]?.jsonPrimitive?.contentOrNull,
            subclass = said["subclass"]?.jsonPrimitive?.contentOrNull,
            brunnel = said["brunnel"]?.jsonPrimitive?.contentOrNull,
            layer = said["layer"]?.jsonPrimitive?.int,
            access = said["access"]?.jsonPrimitive?.contentOrNull,
            foot = said["foot"]?.jsonPrimitive?.contentOrNull,
            isRamp = said["ramp"]?.jsonPrimitive?.int == 1,
            isIndoor = said["indoor"]?.jsonPrimitive?.int == 1,
        )

    private companion object {
        const val SAME_M = 0.01
    }
}
