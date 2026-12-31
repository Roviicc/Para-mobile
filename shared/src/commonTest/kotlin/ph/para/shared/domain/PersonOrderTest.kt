package ph.para.shared.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class PersonOrderTest {
    /** In the order the website's `localeCompare` gives, in English. */
    private val names =
        listOf(
            "’Yung Kanto",
            "(Old) Tala",
            "5th Avenue",
            "n",
            "Ñ",
            "nato",
            "Nato",
            "Ñato",
            "Nz",
            "Paranaque",
            "Parañaque",
            "Paranas",
            "Project 2",
            "Project 2 & 3 Terminal",
            "Project 20",
            "S. Palay",
            "sm fairview",
            "SM Fairview",
            "SM-Fairview",
            "Sta. Ana",
            "tala",
            "Tala",
            "TM. Kalaw",
            "Zabarte",
        )

    /** Two of one second: a full stop sorts before a plus, not as their bytes do. */
    private val times =
        listOf(
            "2026-10-14T03:12:10+00:00",
            "2026-10-14T03:12:11.25+00:00",
            "2026-10-14T03:12:11.5+00:00",
            "2026-10-14T03:12:11+00:00",
        )

    @Test
    fun namesSortAsOnTheWebsite() {
        assertEquals(names, names.reversed().sortedWith(personOrder))
    }

    @Test
    fun timesSortAsOnTheWebsite() {
        assertEquals(times, times.reversed().sortedWith(personOrder))
    }
}
