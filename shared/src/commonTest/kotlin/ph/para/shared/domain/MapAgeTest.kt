package ph.para.shared.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class MapAgeTest {
    private fun daysAt(now: String) = daysSincePublished("2026-12-30T01:12:37Z", Instant.parse(now))

    @Test
    fun onlyWholeDaysCount() {
        assertEquals(0, daysAt("2026-12-31T01:12:36Z"))
        assertEquals(1, daysAt("2026-12-31T01:12:37Z"))
        assertEquals(7, daysAt("2027-01-06T12:00:00Z"))
    }

    @Test
    fun aPhoneWhoseClockIsBehindSeesAMapOfToday() {
        assertEquals(0, daysAt("2020-01-01T00:00:00Z"))
    }

    @Test
    fun aDateThatCannotBeReadHasNoAge() {
        assertNull(daysSincePublished("last night", Instant.parse("2027-01-06T12:00:00Z")))
    }
}
