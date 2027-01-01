package ph.para.shared.model

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

/** Para's own made-up note: its `tests/unit/fixtures/usage-notes.mjs`, field for field. */
private const val PARAS_NOTE =
    """{"schema":1,"source":"android","day":"2027-02-03","version":"0.1.0","opens":3,""" +
        """"opensOffline":1,"trips":7,"tripsShort":2,"searches":5,"searchesNone":4,""" +
        """"nearEmpty":2,"refused":6,"mapLoad":"4","isStale":false,"isWeekFirst":true,""" +
        """"firstDay":"trip"}"""

/** One with no more than a note must have: what was not recorded is left out, and is never null. */
private const val LEAST_NOTE =
    """{"schema":1,"source":"android","day":"2027-02-04","version":"0.1.0","opens":1,""" +
        """"opensOffline":0,"trips":0,"tripsShort":0,"searches":0,"searchesNone":0,""" +
        """"nearEmpty":0,"refused":0,"isStale":false,"isWeekFirst":false}"""

class UsageNoteTest {
    private val parasNote =
        UsageNote(
            day = ManilaDay("2027-02-03"),
            version = "0.1.0",
            opens = 3,
            opensOffline = 1,
            trips = 7,
            tripsShort = 2,
            searches = 5,
            searchesNone = 4,
            nearEmpty = 2,
            refused = 6,
            isStale = false,
            isWeekFirst = true,
            mapLoad = MapLoad.Within4,
            firstDay = FirstDay.Trip,
        )

    private val leastNote =
        UsageNote(
            day = ManilaDay("2027-02-04"),
            version = "0.1.0",
            opens = 1,
            opensOffline = 0,
            trips = 0,
            tripsShort = 0,
            searches = 0,
            searchesNone = 0,
            nearEmpty = 0,
            refused = 0,
            isStale = false,
            isWeekFirst = false,
        )

    private fun fieldsOf(note: String) = Json.parseToJsonElement(note)

    @Test
    fun aNoteHasTheFieldsParaReadsAndNoOther() {
        assertEquals(
            fieldsOf(PARAS_NOTE),
            Json.encodeToJsonElement(UsageNote.serializer(), parasNote),
        )
        assertEquals(
            fieldsOf(LEAST_NOTE),
            Json.encodeToJsonElement(UsageNote.serializer(), leastNote),
        )
    }

    @Test
    fun everyListedAnswerIsSpelledAsParaReadsIt() {
        assertEquals(
            """["2","4","8","15","30","none"]""",
            Json.encodeToString(MapLoad.entries.toList()),
        )
        assertEquals(
            """["none","routes","trip"]""",
            Json.encodeToString(FirstDay.entries.toList()),
        )
    }
}
