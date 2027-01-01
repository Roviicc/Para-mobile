package ph.para.shared.parity

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The comparison itself: what it forgives, and that it fails on everything else. */
class ParityCaseTest {
    private fun differs(
        expected: String,
        actual: String,
    ) = differenceOf(Json.parseToJsonElement(expected), Json.parseToJsonElement(actual))

    @Test
    fun aLastDigitOfMetresOrOfACoordinateIsForgiven() {
        assertNull(differs("""{"metres":10.00}""", """{"metres":10.04}"""))
        assertNull(differs("""{"at":[121.0,14.6]}""", """{"at":[121.000001,14.6]}"""))
    }

    @Test
    fun anythingMoreIsADifference() {
        assertNotNull(differs("""{"metres":10.00}""", """{"metres":10.06}"""))
        assertNotNull(differs("""{"at":[121.0,14.6]}""", """{"at":[121.00001,14.6]}"""))
        assertNotNull(differs("""{"minutes":{"low":5}}""", """{"minutes":{"low":5.01}}"""))
        assertNotNull(differs("""["a","b"]""", """["b","a"]"""))
        assertNotNull(differs("""{"fare":null}""", """{}"""))
        assertNotNull(differs("""{"fare":null}""", """{"fare":"₱14"}"""))
        assertNotNull(differs("""{"count":1}""", """{"count":"1"}"""))
    }

    @Test
    fun aWrongAnswerAndACasePassedOverBothFail() {
        val cases = parityCases("reader.json")
        checkParity("reader.json", cases.size) { it.expected }
        assertFailsWith<AssertionError> {
            checkParity("reader.json", cases.size) { Json.parseToJsonElement("{}") }
        }
        assertFailsWith<AssertionError> {
            checkParity("reader.json", cases.size, isAsked = { it.number > 0 }) { it.expected }
        }
    }

    @Test
    fun theCasesAreAllHere() {
        val counts =
            CASE_FILES.associateWith { parityCases(it).size }
        assertEquals(4395, counts.values.sum(), "$counts")
    }

    private companion object {
        val CASE_FILES =
            listOf(
                "boarding.json",
                "directions.json",
                "fares.json",
                "fares-from-file.json",
                "hotspots.json",
                "lists.json",
                "nearby.json",
                "reader.json",
                "rides.json",
                "timelines.json",
            )
    }
}
