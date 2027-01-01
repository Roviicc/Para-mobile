package ph.para.shared.parity

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import ph.para.shared.data.MapTooNewException
import ph.para.shared.data.RefusedFileException
import ph.para.shared.data.readFareFile
import ph.para.shared.domain.PricedRide
import ph.para.shared.domain.RideFare
import ph.para.shared.domain.manilaDate
import ph.para.shared.domain.peso
import ph.para.shared.domain.pesoRange
import kotlin.test.Test
import kotlin.time.Instant

class FareParityTest {
    @Test
    fun aRideCostsTheSameFromTheFileAlone() =
        checkParity(
            "fares-from-file.json",
            count = 1262,
            isAsked = { it.rule == "fareFromFile" },
        ) { case ->
            val fares =
                when (val file = case.text("file")) {
                    "published" -> ParityFares.published
                    "made-up" -> ParityFares.madeUp
                    else -> error("No fares called $file")
                }
            val ride =
                PricedRide(
                    mode = case.text("mode"),
                    line = case.textOrNull("line"),
                    metres = case.number("metres"),
                    from = case.textOrNull("from"),
                    to = case.textOrNull("to"),
                    date = case.text("date"),
                )
            when (val fare = fares.of(ride)) {
                RideFare.Free -> JsonPrimitive("free")
                else -> json(fare)
            }
        }

    @Test
    fun aFareFileIsReadOrRefusedAsTheWebsiteDoes() =
        checkParity(
            "fares-from-file.json",
            count = 13,
            isAsked = { it.rule == "readFareFile" },
        ) { case ->
            try {
                readFareFile(case.input.getValue("file").jsonObject)
                buildJsonObject { put("isRefused", false) }
            } catch (error: RefusedFileException) {
                buildJsonObject {
                    put("isRefused", true)
                    put("isTooNew", error is MapTooNewException)
                }
            }
        }

    @Test
    fun aRoadRideCostsTheSameByDistanceAndDate() =
        checkFares("rideFare", count = 160) { case ->
            val ride = ride(case, mode = case.text("mode"), metres = case.number("metres"))
            val fare = (ParityFares.published.of(ride) as? RideFare.Pesos)?.fare
            // The website asks for each fare apart, so no fare is two nulls.
            buildJsonObject {
                put("regular", fare?.regular)
                put("discounted", fare?.discounted)
            }
        }

    @Test
    fun aTrainRideCostsTheSameBetweenEveryTwoStations() =
        checkFares("railFares", count = 978) { case ->
            val stations = ride(case, mode = "lrt", metres = 1.0)
            json(
                ParityFares.published.of(
                    stations.copy(
                        line = case.text("line"),
                        from = case.text("from"),
                        to = case.text("to"),
                    ),
                ),
            )
        }

    @Test
    fun pesosAreWrittenTheSame() {
        checkFares("peso", count = 4) { JsonPrimitive(peso(it.number("centavos").toInt())) }
        checkFares("pesoRange", count = 4) {
            JsonPrimitive(pesoRange(it.number("low").toInt(), it.number("high").toInt()))
        }
    }

    @Test
    fun theDayTurnsAtManilasMidnight() =
        checkFares("manilaDate", count = 3) {
            JsonPrimitive(manilaDate(Instant.parse(it.text("instant"))))
        }

    private fun ride(
        case: ParityCase,
        mode: String,
        metres: Double,
    ) = PricedRide(mode, line = null, metres, from = null, to = null, date = case.text("date"))

    private fun checkFares(
        rule: String,
        count: Int,
        answer: (ParityCase) -> JsonElement,
    ) = checkParity("fares.json", count, isAsked = { it.rule == rule }, answer = answer)
}

/** The website's other cases say the ferry has no fare, and its cards write "Free" themselves. */
internal fun json(fare: RideFare?): JsonElement =
    when (fare) {
        null, RideFare.Free -> {
            JsonNull
        }

        is RideFare.Pesos -> {
            buildJsonObject {
                put("regular", fare.fare.regular)
                put("discounted", fare.fare.discounted)
            }
        }
    }
