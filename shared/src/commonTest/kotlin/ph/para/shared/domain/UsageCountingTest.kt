package ph.para.shared.domain

import ph.para.shared.model.DayCounts
import ph.para.shared.model.FirstDay
import ph.para.shared.model.ManilaDay
import ph.para.shared.model.MapLoad
import ph.para.shared.model.SearchOutcome
import ph.para.shared.model.UsageLog
import ph.para.shared.model.UsageNote
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val VERSION = "0.1.0"
private val MONDAY = ManilaDay("2027-02-01")
private val TUESDAY = ManilaDay("2027-02-02")
private val WEDNESDAY = ManilaDay("2027-02-03")
private val NEXT_MONDAY = ManilaDay("2027-02-08")

/** A phone that has had Para for a while, and was last used the week before. */
private val KNOWN = UsageLog(hasOpenedBefore = true, lastWeek = ManilaDay("2027-01-25"))

private fun UsageLog.openedOn(day: ManilaDay) =
    opened(day, VERSION, isNewOpen = true, isFreshStart = true)

private fun UsageLog.cameBackOn(day: ManilaDay) =
    opened(day, VERSION, isNewOpen = false, isFreshStart = false)

private fun UsageLog.times(
    count: Int,
    step: UsageLog.() -> UsageLog,
): UsageLog = (1..count).fold(this) { log, _ -> log.step() }

private val UsageLog.counts: DayCounts
    get() = assertNotNull(counting)

/** The one note a day makes once it is over. */
private fun UsageLog.noteOf(day: ManilaDay): UsageNote =
    withDayOver(day.plusDays(1)).unsent.single { it.day == day }

class UsageCountingTest {
    @Test
    fun aDayTurnsAtManilasMidnight() {
        assertEquals(MONDAY, manilaDay(Instant.parse("2027-02-01T15:59:59Z")))
        assertEquals(TUESDAY, manilaDay(Instant.parse("2027-02-01T16:00:00Z")))
    }

    @Test
    fun aWeekIsFromMondayToSunday() {
        assertEquals(MONDAY, MONDAY.monday)
        assertEquals(MONDAY, ManilaDay("2027-02-07").monday)
        assertEquals(NEXT_MONDAY, NEXT_MONDAY.monday)
        assertEquals(ManilaDay("2026-12-28"), ManilaDay("2027-01-03").monday)
    }

    @Test
    fun aShortAbsenceIsTheSameOpen() {
        val log = KNOWN.openedOn(MONDAY).cameBackOn(MONDAY)
        assertEquals(1, log.counts.opens)
        assertEquals(2, log.openedOn(MONDAY).counts.opens)
    }

    @Test
    fun anAppUsedPastMidnightOpensTheNewDay() {
        val before = KNOWN.openedOn(MONDAY).lookedUpTrip()
        assertEquals(before, before.used(MONDAY, VERSION))
        val after = before.used(TUESDAY, VERSION)
        assertEquals(TUESDAY, after.counts.day)
        assertEquals(1, after.counts.opens)
        assertEquals(0, after.counts.trips)
        assertEquals(1, after.unsent.single().trips)
    }

    @Test
    fun aShortAbsenceOverMidnightOpensTheNewDay() =
        assertEquals(
            1,
            KNOWN
                .openedOn(MONDAY)
                .cameBackOn(TUESDAY)
                .counts.opens,
        )

    @Test
    fun whatHappensAfterTheDayIsMadeIntoANoteIsDropped() {
        val log = KNOWN.openedOn(MONDAY).withDayOver(TUESDAY)
        assertNull(log.counting)
        assertEquals(log, log.lookedUpTrip().refused(TUESDAY).searched(SearchOutcome.Found))
    }

    @Test
    fun aDayStillGoingOnMakesNoNote() {
        val log = KNOWN.openedOn(MONDAY)
        assertEquals(log, log.withDayOver(MONDAY))
    }

    @Test
    fun theFirstDayIsToldOnceAndSaysHowFarItGot() {
        val first = UsageLog().openedOn(MONDAY)
        assertEquals(FirstDay.Nothing, first.noteOf(MONDAY).firstDay)
        assertEquals(FirstDay.Routes, first.sawRoutes().noteOf(MONDAY).firstDay)
        val trip = first.lookedUpTrip().sawRoutes()
        assertEquals(FirstDay.Trip, trip.noteOf(MONDAY).firstDay)
        assertEquals(FirstDay.Nothing, first.closedTripEarly().noteOf(MONDAY).firstDay)
        val second = trip.openedOn(TUESDAY).lookedUpTrip().sawRoutes()
        assertNull(second.noteOf(TUESDAY).firstDay)
    }

    @Test
    fun aWeekIsCountedOnItsFirstDayOpenAlone() {
        val monday = KNOWN.openedOn(MONDAY)
        assertTrue(monday.counts.isWeekFirst)
        val wednesday = monday.openedOn(WEDNESDAY)
        assertFalse(wednesday.counts.isWeekFirst)
        assertTrue(wednesday.openedOn(NEXT_MONDAY).counts.isWeekFirst)
        assertTrue(KNOWN.openedOn(WEDNESDAY).counts.isWeekFirst)
    }

    @Test
    fun aClockPutBackOverMidnightGoesOnWithTheDay() {
        val log = KNOWN.openedOn(MONDAY).openedOn(TUESDAY)
        val back = log.openedOn(MONDAY)
        assertEquals(TUESDAY, back.counts.day)
        assertEquals(2, back.counts.opens)
        assertEquals(log.unsent, back.unsent)
    }

    @Test
    fun aClockPutBackOverAMondaysMidnightCountsTheWeekOnce() {
        val sunday = ManilaDay("2027-02-07")
        val log = KNOWN.openedOn(NEXT_MONDAY).withDayOver(NEXT_MONDAY.plusDays(1))
        assertFalse(log.openedOn(sunday).counts.isWeekFirst)
    }

    @Test
    fun aDayAndAWeekFromAClockFarAheadAreForgotten() {
        val log = KNOWN.openedOn(ManilaDay("2028-06-01")).openedOn(MONDAY)
        assertEquals(MONDAY, log.counts.day)
        assertTrue(log.counts.isWeekFirst)
        assertEquals(emptyList(), log.unsent)
    }

    @Test
    fun aDayDroppedForItsClockLeavesItsFirstsToTheNext() {
        val firstEver = UsageLog().openedOn(ManilaDay("2028-06-01")).openedOn(MONDAY)
        assertEquals(FirstDay.Nothing, firstEver.counts.firstDay)
        assertNull(firstEver.openedOn(TUESDAY).counts.firstDay)
        assertTrue(
            KNOWN
                .openedOn(WEDNESDAY)
                .openedOn(MONDAY)
                .counts.isWeekFirst,
        )
    }

    @Test
    fun anOpenIsOfflineOrEmptyAtMostOnce() {
        val log = KNOWN.openedOn(MONDAY).times(3) { unanswered().foundNoneNear() }
        assertEquals(1, log.counts.opensOffline)
        assertEquals(1, log.counts.nearEmpty)
        val next = log.openedOn(MONDAY).unanswered().foundNoneNear()
        assertEquals(2, next.counts.opensOffline)
        assertEquals(2, next.counts.nearEmpty)
    }

    @Test
    fun aPartStopsAtTheCeilingWithItsWhole() {
        val opens =
            KNOWN
                .times(20) { openedOn(MONDAY) }
                .times(5) { openedOn(MONDAY).unanswered().foundNoneNear() }
                .counts
        assertEquals(20, opens.opens)
        assertEquals(0, opens.opensOffline)
        assertEquals(0, opens.nearEmpty)
        val searches =
            KNOWN
                .openedOn(MONDAY)
                .times(20) { searched(SearchOutcome.Found).endedSearch() }
                .times(5) { searched(SearchOutcome.Nothing).endedSearch() }
                .counts
        assertEquals(20, searches.searches)
        assertEquals(0, searches.searchesNone)
    }

    @Test
    fun everyNumberHasItsCeiling() {
        val note =
            KNOWN
                .times(99) {
                    openedOn(MONDAY)
                        .unanswered()
                        .foundNoneNear()
                        .lookedUpTrip()
                        .closedTripEarly()
                        .searched(SearchOutcome.Nothing)
                        .endedSearch()
                        .refused(MONDAY)
                }.noteOf(MONDAY)
        val counts =
            with(note) {
                listOf(
                    opens,
                    opensOffline,
                    nearEmpty,
                    trips,
                    tripsShort,
                    searches,
                    searchesNone,
                )
            }
        assertEquals(List(7) { 20 }, counts)
        assertEquals(50, note.refused)
    }

    @Test
    fun aSearchIsCountedOnceByHowItStoodLast() {
        val open = KNOWN.openedOn(MONDAY)
        val retyped = open.searched(SearchOutcome.Found).searched(SearchOutcome.Nothing)
        assertEquals(0, retyped.counts.searches)
        val ended = retyped.endedSearch().endedSearch().counts
        assertEquals(1, ended.searches)
        assertEquals(1, ended.searchesNone)
        val picked = open.searched(SearchOutcome.Picked).searched(SearchOutcome.Nothing)
        assertEquals(0, picked.endedSearch().counts.searchesNone)
    }

    @Test
    fun aSearchLeftOpenIsInTheDaysNote() {
        val note = KNOWN.openedOn(MONDAY).searched(SearchOutcome.Nothing).noteOf(MONDAY)
        assertEquals(1, note.searches)
        assertEquals(1, note.searchesNone)
    }

    @Test
    fun aRefusalOfAnotherDayIsNotTheDays() {
        val log = KNOWN.openedOn(MONDAY)
        assertEquals(1, log.refused(MONDAY).counts.refused)
        assertEquals(0, log.refused(TUESDAY).counts.refused)
    }

    @Test
    fun onlyTheDaysFirstFreshStartIsTimed() {
        val first = KNOWN.openedOn(MONDAY)
        val timed = first.timedMap(MapLoad.Within4)
        assertEquals(MapLoad.Within4, timed.counts.mapLoad)
        assertEquals(timed, timed.timedMap(MapLoad.NotDrawn))
        val leftTooSoon = first.timedMap(null).openedOn(MONDAY)
        assertNull(leftTooSoon.timedMap(MapLoad.Within2).counts.mapLoad)
        // Ended by Android before it was timed, which the next start is no answer for.
        assertNull(
            first
                .openedOn(MONDAY)
                .timedMap(MapLoad.Within2)
                .counts.mapLoad,
        )
    }

    @Test
    fun aLoadBegunTheDayBeforeIsNotTheNewDays() {
        val log = KNOWN.openedOn(MONDAY).used(TUESDAY, VERSION)
        assertNull(log.timedMap(MapLoad.Within2).counts.mapLoad)
        val freshLater = log.openedOn(TUESDAY).timedMap(MapLoad.Within8)
        assertEquals(MapLoad.Within8, freshLater.counts.mapLoad)
    }

    @Test
    fun aMapsLoadHasSixSizes() {
        val sizes =
            mapOf(
                2.seconds to MapLoad.Within2,
                2_001.milliseconds to MapLoad.Within4,
                4.seconds to MapLoad.Within4,
                8.seconds to MapLoad.Within8,
                15.seconds to MapLoad.Within15,
                30.seconds to MapLoad.Within30,
                30_001.milliseconds to MapLoad.NotDrawn,
            )
        assertEquals(sizes, sizes.mapValues { mapLoadOf(it.key) })
        assertNull(mapLoadLeftAfter(3_999.milliseconds))
        assertEquals(MapLoad.NotDrawn, mapLoadLeftAfter(4.seconds))
    }

    @Test
    fun aMapIsStaleMoreThanFourteenDaysAfterItWasConfirmed() {
        val open = KNOWN.openedOn(MONDAY)
        val end = Instant.parse("2027-02-01T16:00:00Z")
        assertFalse(open.confirmedMap(end - 14.days).counts.isStale)
        val stale = open.confirmedMap(end - 14.days - 1.seconds)
        assertTrue(stale.counts.isStale)
        assertFalse(open.confirmedMap(null).counts.isStale)
        // The day ended stale, whatever the phone has heard since.
        assertTrue(stale.confirmedMap(end + 3.seconds).counts.isStale)
        assertFalse(stale.confirmedMap(end - 1.seconds).counts.isStale)
    }

    @Test
    fun sevenNotesAreKeptTheNewestAndNoneOverThirtyDaysOld() {
        val eightDays =
            (0..7).fold(KNOWN) { log, day -> log.openedOn(MONDAY.plusDays(day)) }
        val kept = eightDays.withDayOver(MONDAY.plusDays(8)).unsent
        assertEquals((1..7).map { MONDAY.plusDays(it) }, kept.map { it.day })
        val old = KNOWN.openedOn(MONDAY)
        assertEquals(1, old.withDayOver(MONDAY.plusDays(30)).unsent.size)
        assertEquals(0, old.withDayOver(MONDAY.plusDays(31)).unsent.size)
        val waiting = old.withDayOver(TUESDAY)
        assertEquals(0, waiting.withDayOver(MONDAY.plusDays(31)).unsent.size)
    }
}
