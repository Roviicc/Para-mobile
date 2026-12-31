package ph.para.shared.parity

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import ph.para.shared.domain.Fare
import ph.para.shared.domain.Fares
import ph.para.shared.domain.manilaDate
import ph.para.shared.domain.peso
import ph.para.shared.domain.pesoRange
import ph.para.shared.domain.railLineOf
import ph.para.shared.model.TransportMode
import kotlin.test.Test
import kotlin.time.Instant

class FareParityTest {
    private val fares = Fares()

    @Test
    fun aRoadRideCostsTheSameByDistanceAndDate() =
        checkFares("rideFare", count = 160) { case ->
            val mode = TransportMode.entries.first { it.inFile == case.text("mode") }
            val fare = fares.byDistance(mode, case.number("metres"), case.text("date"))
            // The website asks for each fare apart, so no fare is two nulls.
            buildJsonObject {
                put("regular", fare?.regular)
                put("discounted", fare?.discounted)
            }
        }

    @Test
    fun aTrainRideCostsTheSameBetweenEveryTwoStations() =
        checkFares("railFares", count = 978) { case ->
            val line = checkNotNull(railLineOf(case.text("line")))
            json(fares.byStation(line, case.text("from"), case.text("to"), case.text("date")))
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

    private fun checkFares(
        rule: String,
        count: Int,
        answer: (ParityCase) -> JsonElement,
    ) = checkParity("fares.json", count, isAsked = { it.rule == rule }, answer = answer)
}

internal fun json(fare: Fare?): JsonElement =
    if (fare == null) {
        JsonNull
    } else {
        buildJsonObject {
            put("regular", fare.regular)
            put("discounted", fare.discounted)
        }
    }
