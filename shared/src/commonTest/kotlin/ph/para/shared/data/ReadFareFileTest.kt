package ph.para.shared.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import ph.para.shared.parity.readFixture
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

/** What refuses the fares beyond the website's own cases, each from the contract. */
class ReadFareFileTest {
    private val published = readFixture("fare-file-published.json")

    private fun read(text: String) = readFareFile(Json.parseToJsonElement(text).jsonObject)

    private fun refuses(
        what: String,
        old: String,
        new: String,
    ) {
        val broken = published.replaceFirst(old, new)
        check(broken != published) { "$what: nothing was changed" }
        assertFailsWith<UnreadableFileException>(what) { read(broken) }
    }

    @Test
    fun anyPartThatCannotBeReadRefusesTheFile() {
        assertNotNull(read(published))
        refuses("no source", "\"source\": \"LTFRB fare guide of 8 Oct 2023\"", "\"x\": 1")
        refuses("a day there is not", "2023-10-08", "2023-02-30")
        refuses("a day written otherwise", "2023-10-08", "2023-10-8")
        refuses("a quoted number", "\"minimum\": 1300", "\"minimum\": \"1300\"")
        refuses("part of a centavo", "\"minimum\": 1300", "\"minimum\": 1300.5")
        refuses("a minimum of nought", "\"minimum\": 1300", "\"minimum\": 0")
        refuses("more off than the fare", "\"discount_percent\": 20", "\"discount_percent\": 101")
        refuses("no rounding", "\"round_to\": 25", "\"round_to\": 0")
        refuses("a station with no name", "[\"Dr. Santos\"]", "[]")
        refuses("a station too many", "[\"Dr. Santos\"]", "[\"Dr. Santos\"],[\"Another\"]")
        refuses("no list of free modes", "\"free\"", "\"freed\"")
    }

    @Test
    fun aTicketCheaperThanTheCardOrAFareInOneGridAloneRefusesTheFile() {
        val grids = { card: String, ticket: String ->
            val prices = """{"card":[[$card]],"ticket":[[$ticket]]}"""
            """{"schema":1,"free":[],"by_distance":[],"by_station":[{"line":"L",
                "stations":[["Uno"]],"tables":[{"from":"2026-01-01","source":"Made up",
                "regular":$prices,"discounted":$prices}]}]}"""
        }
        assertNotNull(read(grids("1300", "1300")))
        assertNotNull(read(grids("null", "null")))
        val wrong =
            listOf("1400" to "1300", "null" to "1300", "1300" to "null") +
                // A fare that is not a whole number of centavos.
                listOf("\"1300\"", "1300.5", "-1300").map { it to it }
        for ((card, ticket) in wrong) {
            assertFailsWith<UnreadableFileException> { read(grids(card, ticket)) }
        }
    }
}
