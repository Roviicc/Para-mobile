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

    @Test
    fun aMapIsTooOldOnceNobodyHasCheckedItForTwoWeeks() {
        val now = Instant.parse("2027-01-15T02:00:00Z")
        val isTooOld = { checkedAt: String? ->
            isMapTooOld("2026-11-01T00:00:00Z", checkedAt?.let(Instant::parse), now)
        }
        assertEquals(false, isTooOld("2027-01-01T02:00:01Z"))
        assertEquals(true, isTooOld("2027-01-01T02:00:00Z"))
        // Checked while the phone's clock ran ahead, or far behind: its publishing day decides.
        assertEquals(true, isTooOld("2027-03-01T02:00:00Z"))
        val thisWeek = "2027-01-10T00:00:00Z"
        assertEquals(false, isMapTooOld(thisWeek, Instant.parse("2027-03-01T02:00:00Z"), now))
        assertEquals(false, isMapTooOld(thisWeek, Instant.parse("1970-01-02T00:00:00Z"), now))
        // With no word of a check, the day it was published is all there is.
        assertEquals(true, isTooOld(null))
        assertEquals(false, isMapTooOld("2027-01-10T00:00:00Z", checkedAt = null, now))
        assertEquals(false, isMapTooOld("soon", checkedAt = null, now))
    }

    @Test
    fun theLaterOfTwoMapsIsToldByItsDate() {
        assertEquals(true, isPublishedBefore("2027-01-01T00:00:00Z", "2027-01-01T00:00:00.5Z"))
        assertEquals(false, isPublishedBefore("2027-01-01T00:00:00Z", "2027-01-01T00:00:00Z"))
        assertEquals(false, isPublishedBefore("soon", "2027-01-01T00:00:00Z"))
    }
}
