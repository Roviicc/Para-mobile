package ph.para.shared.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import ph.para.shared.model.BesideStop
import ph.para.shared.model.Bound
import ph.para.shared.model.PublishedMap
import ph.para.shared.model.TransportMode
import ph.para.shared.parity.ParityMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReadPublishedFilesTest {
    private fun jsonObject(text: String): JsonObject = assertNotNull(jsonObjectOrNull(text))

    private fun indexWith(
        direction: String = DIRECTION,
        stop: String = STOP,
        link: String = LINK,
        more: String = "",
    ): JsonObject =
        jsonObject(
            """{"schema":6,"published_at":"2026-12-31T00:00:00Z","variants":[$DIRECTION,$direction],
            |"stops":[$stop],"links":[$link]$more}
            """.trimMargin(),
        )

    /** Reads an index whose second direction, hotspot and link are as given. */
    private fun read(
        direction: String = DIRECTION,
        stop: String = STOP,
        link: String = LINK,
    ): PublishedMap = readIndexFile(indexWith(direction, stop, link))

    @Test
    fun everyRowOfARealPublishedMapIsRead() {
        for (map in listOf(ParityMap.kept, ParityMap.madeUp)) {
            assertEquals(0, map.published.skipped)
            assertEquals(map.index["variants"]?.jsonArray?.size, map.published.directions.size)
            assertEquals(map.index["stops"]?.jsonArray?.size, map.published.hotspots.size)
            assertEquals(map.index["links"]?.jsonArray?.size, map.published.links.size)
        }
        assertTrue(
            ParityMap.kept.lineFiles.values
                .all { it.line != null && it.pass != null },
        )
    }

    @Test
    fun aWordJsonDoesNotHaveIsNoFile() {
        for (word in listOf("12d", "0x1p3", "NaN", "01", "+1", "1.", "Infinity", "hello")) {
            assertNull(jsonObjectOrNull("""{"rows":[{"metres":$word}]}"""), word)
        }
        for (word in listOf("12", "-0.5", "1e3", "2.5E-7", "null", "true", "\"hello\"")) {
            assertNotNull(jsonObjectOrNull("""{"rows":[{"metres":$word}]}"""), word)
        }
    }

    @Test
    fun aRowOfTheWrongTypesIsLeftOut() {
        assertEquals(0, read().skipped)
        val unreadable =
            listOf(
                DIRECTION.replace("\"reversed\":false", "\"reversed\":\"false\""),
                DIRECTION.replace("\"metres\":12.5", "\"metres\":\"12.5\""),
                DIRECTION.replace("\"id\":\"v1\"", "\"id\":1"),
                DIRECTION.replace("[121.0,14.6]", "[121.0,14.6,3.0]"),
                DIRECTION.replace("[121.0,14.6]", "[\"121.0\",14.6]"),
                DIRECTION.replace("[121.0,14.6]", "[1e999,14.6]"),
                DIRECTION.replace("LineString", "MultiPoint"),
                DIRECTION.replace("\"via\":null,", ""),
                "7",
            )
        for (direction in unreadable) {
            assertEquals(1, read(direction = direction).directions.size, direction)
        }
        assertEquals(emptyList(), read(link = LINK.replace("3", "\"3\"")).links)
        val withoutItsNote = read(stop = STOP.replace("\"note\":null,", ""))
        assertEquals(emptyList(), withoutItsNote.hotspots)
        assertEquals(emptyList(), withoutItsNote.links)
    }

    @Test
    fun aBoxWithABoundKnowsWhichDirectionsStopAtIt() {
        val bounded = STOP.replace("\"note\":null,", "\"note\":null,\"bound\":\"Eastbound\",")
        val hotspot = read(stop = bounded).hotspots.single()
        assertEquals(Bound.Eastbound, hotspot.bound)
        assertEquals(setOf("v1"), hotspot.directionIds)
        assertNull(read().hotspots.single().directionIds)
    }

    @Test
    fun aRefusalSaysWhichRowItCouldNotRead() {
        val none =
            jsonObject(
                """{"schema":6,"published_at":"","variants":[{"id":"v9"}],"stops":[],"links":[]}""",
            )
        val error = assertFailsWith<UnreadableFileException> { readIndexFile(none) }
        assertTrue("v9" in error.message.orEmpty(), error.message)
    }

    @Test
    fun aLicenceThatIsNotTextRefusesTheFile() {
        assertFailsWith<UnreadableFileException> {
            readIndexFile(indexWith(more = ",\"license\":5"))
        }
    }

    @Test
    fun aPageInPlaceOfAFileIsNotJson() {
        assertNull(jsonObjectOrNull("<!doctype html><html><body>Para</body></html>"))
        assertNull(jsonObjectOrNull("<html></html>"))
        assertNull(jsonObjectOrNull(""))
        assertNull(jsonObjectOrNull("""{"schema":6,"""))
        assertNull(jsonObjectOrNull("[]"))
    }

    @Test
    fun aLineFileBringsItsStretchesAndTheBoxesBesideIt() {
        val file = readLineFile(jsonObject(lineFile(beside = BESIDE)), "v1")
        val pass = assertNotNull(file.pass)
        assertEquals("k", pass.key)
        assertEquals(1, pass.stretches.size)
        assertEquals(listOf(BesideStop("s1", fromM = 1.0, toM = 2.5)), pass.beside)
        assertEquals(emptyList(), readLineFile(jsonObject(lineFile()), "v1").pass?.beside)
    }

    @Test
    fun stretchesThatCannotBeReadAreNoneAndTheLineStays() {
        val unreadable =
            listOf(
                lineFile(beside = """[{"id":"s1"}]"""),
                // More boxes than stretches.
                lineFile(beside = "[${BESIDE.trim('[', ']')},${BESIDE.trim('[', ']')}]"),
                lineFile(pass = "[[[121.0,14.6]]]"),
                lineFile(pass = "null"),
                lineFile(key = "5"),
            )
        for (text in unreadable) {
            val file = readLineFile(jsonObject(text), "v1")
            assertNull(file.pass, text)
            assertEquals(2, file.line?.points?.size, text)
        }
    }

    @Test
    fun everyModeOfTheContractIsRead() {
        val modes =
            listOf("jeepney", "e_jeepney", "uv_express", "bus", "p2p") +
                listOf("tricycle", "lrt", "mrt", "ferry", "busway")
        assertEquals(
            TransportMode.entries,
            modes.map { mode ->
                read(direction = DIRECTION.replace("jeepney", mode))
                    .directions
                    .last()
                    .route.mode
            },
        )
    }

    private fun lineFile(
        pass: String = "[[[121.0,14.6],[121.1,14.6]]]",
        key: String = "\"k\"",
        beside: String = "null",
    ): String =
        """{"schema":2,"id":"v1","shape":$SHAPE,"pass":$pass,"passKey":$key,"beside":$beside}"""

    private companion object {
        const val SHAPE = """{"type":"LineString","coordinates":[[121.0,14.6],[121.1,14.6]]}"""
        const val BESIDE = """[{"id":"s1","from":1,"to":2.5}]"""
        const val ROUTE =
            """{"id":"r","signboard":null,"long_name":null,"mode":"jeepney","fare_note":null,""" +
                """"head_stop_id":"s1","tail_stop_id":"s2","via":null,"name":"A – B"}"""
        const val DIRECTION =
            """{"id":"v1","route_id":"r","direction_name":"A → B","origin_terminal":null,""" +
                """"destination_terminal":null,"overview":$SHAPE,"reversed":false,""" +
                """"confidence":"drawn","metres":12.5,"route":$ROUTE}"""
        const val STOP =
            """{"id":"s1","name":"A","informal":null,"aliases":[],"kind":"hintuan",""" +
                """"point":{"type":"Point","coordinates":[121.0,14.6]},"area":null,""" +
                """"note":null,"created_at":"2026-12-31T00:00:00Z"}"""
        const val LINK = """{"route_variant_id":"v1","stop_id":"s1","stop_sequence":3}"""
    }
}
