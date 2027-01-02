package ph.para.app.map

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import ph.para.app.Frames
import ph.para.app.location.turnBetween
import ph.para.app.sheet.Release
import ph.para.app.sheet.SheetRest
import ph.para.app.sheet.SheetState
import ph.para.shared.model.LngLat
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val TALL = 800f
private const val FRAME_MS = 16L

/** Closer than a pixel. */
private const val CLOSE = 0.3f

private val HERE = LngLat(121.02, 14.6)

/** What is looked at stays in the middle of the map in sight as the sheet over it moves. */
@OptIn(ExperimentalCoroutinesApi::class)
class SheetFollowTest {
    private class Phone(
        private val scope: TestScope,
    ) {
        val map = LevelMap(MapCamera(HERE, zoom = 14.0), padding = 400.0)
        val follow = SheetFollow { scope.testScheduler.currentTime }
        val first = sheet()
        var shown = first
            private set

        init {
            follow.map = map
            show(first, level = 0)
        }

        fun sheet(share: Float = 0.5f) =
            SheetState(SheetRest.Share(share)).apply { measure(TALL, contentDp = null) }

        fun show(
            sheet: SheetState,
            level: Int,
            holds: String = "$level",
        ) {
            shown.onMove = {}
            shown = sheet
            follow.show(SheetOnMap(sheet, level, isCard = level > 0, holds))
            sheet.onMove = follow::onSheet
        }

        /** As the screen has it while the map moves. */
        suspend fun frames(count: Int = 30) =
            repeat(count) {
                delay(FRAME_MS)
                follow.onFrame()
            }

        /** Drags the sheet in steps, a frame each. */
        suspend fun drag(
            byDp: Float,
            onStep: () -> Unit = {},
        ) = repeat(10) {
            shown.dragBy(byDp / 10)
            onStep()
            frames(1)
        }

        suspend fun letGo(velocity: Float = 0f) {
            shown.letGo(Release(velocity))
            frames()
        }

        fun isInTheMiddle(point: LngLat): Boolean {
            val at = map.screenOf(point)
            return abs(at.x - 200) < CLOSE && abs(at.y - (TALL - shown.shownDp) / 2) < CLOSE
        }

        /** What moves as the map does. */
        fun hereY() = map.screenOf(HERE).y
    }

    private fun test(block: suspend TestScope.(Phone) -> Unit) =
        TestScope().let { scope ->
            scope.runTest { launch(Frames(scope)) { block(Phone(scope)) } }
        }

    @Test
    fun thePointInTheMiddleStaysThereUnderAFingerAndThroughAThrow() =
        test { phone ->
            phone.drag(byDp = 250f) { assertTrue(phone.isInTheMiddle(HERE)) }
            assertTrue(phone.follow.isMoving)
            val throwing = launch(Frames(this)) { phone.letGo(velocity = -1f) }
            while (throwing.isActive) {
                delay(FRAME_MS)
                assertTrue(phone.isInTheMiddle(HERE))
            }
            assertTrue(phone.shown.shownDp < 450f)
            assertFalse(phone.follow.isMoving)
        }

    /** There is no map in sight behind the status bar for what is looked at to keep clear of. */
    @Test
    fun theMapStandsStillWhileTheSheetGoesBehindTheStatusBar() =
        test { phone ->
            phone.first.measure(TALL, contentDp = null, aboveDp = 24f)
            phone.drag(byDp = 400f)
            val there = phone.map.camera()
            val below = phone.map.roomBelow()
            phone.drag(byDp = 24f)
            assertEquals(TALL + 24, phone.shown.shownDp)
            assertEquals(there, phone.map.camera())
            assertEquals(below, phone.map.roomBelow())
        }

    @Test
    fun aMapThatTurnsWithTheCommuterGoesOnTurningUnderTheSheet() =
        test { phone ->
            phone.map.put(MapCamera(HERE, zoom = 14.0, bearing = 350.0), above = 400.0)
            phone.follow.inView.commuterAt = { HERE }
            phone.follow.inView.commuterFaces = 350.0
            phone.drag(byDp = -100f)
            phone.follow.inView.commuterFaces = 10.0
            phone.follow.isLate = true
            phone.frames(1)
            // On its way the short way round, through north.
            val turned = turnBetween(350.0, phone.map.camera().bearing)
            assertTrue(turned in 0.0..19.0, "$turned")
            phone.frames()
            assertEquals(10.0, phone.map.camera().bearing, absoluteTolerance = 0.01)
        }

    @Test
    fun theCommuterStaysInTheMiddleAsTheirDotGlides() =
        test { phone ->
            var at = HERE
            phone.follow.inView.commuterAt = { at }
            phone.drag(byDp = -200f) {
                assertTrue(phone.isInTheMiddle(at))
                at = at.copy(lng = at.lng + 0.00001)
            }
            // Held still, the map goes on with the dot.
            at = at.copy(lat = at.lat + 0.0001)
            phone.follow.isLate = true
            repeat(5) {
                phone.frames(1)
                at = at.copy(lng = at.lng + 0.00001)
            }
            phone.frames(20)
            assertTrue(phone.isInTheMiddle(at))
        }

    @Test
    fun aMapMovedByHandBetweenTwoDragsKeepsWhatIsInTheMiddleThen() =
        test { phone ->
            phone.drag(byDp = 100f)
            phone.letGo()
            phone.follow.onHand(hasMoved = true)
            val there = LngLat(121.05, 14.62)
            phone.map.put(MapCamera(there, zoom = 14.0), above = 500.0)
            phone.drag(byDp = -100f) { assertTrue(phone.isInTheMiddle(there)) }
        }

    /** The sheet was taken before the map's own throw was over, so no rest of the map told of it. */
    @Test
    fun aMiddleNobodyWasToldOfIsToldAsTheSheetRestsAndNoOther() =
        test { phone ->
            val told = mutableListOf<LngLat?>()
            phone.follow.onRest = { _, middle ->
                told += middle
                if (middle != null) phone.follow.inView.isUnread = false
            }
            phone.follow.onHand(hasMoved = true)
            phone.drag(byDp = 100f)
            phone.letGo()
            assertTrue(phone.isInTheMiddle(requireNotNull(told.single())))
            phone.drag(byDp = 50f)
            phone.letGo()
            assertEquals(2, told.size)
            assertNull(told.last())
        }

    @Test
    fun aMapBeingMovedByHandAsTheSheetRestsIsNotToldOfYet() =
        test { phone ->
            var isTold = false
            phone.follow.onRest = { _, _ -> isTold = true }
            phone.drag(byDp = 100f)
            phone.follow.onHand(hasMoved = true)
            phone.letGo()
            assertFalse(isTold)
        }

    @Test
    fun aPlaceFlownToAsItsCardWasCaughtOnItsWayInEndsInTheMiddle() =
        test { phone ->
            val card = phone.sheet()
            card.comeFrom(700f)
            phone.show(card, level = 1)
            val onEnd = phone.follow.onAppMove(isFlight = true)
            phone.drag(byDp = -50f)
            val place = LngLat(121.05, 14.62)
            phone.map.put(MapCamera(place, zoom = 15.0), above = 400.0)
            onEnd()
            phone.frames()
            assertTrue(phone.isInTheMiddle(place))
        }

    @Test
    fun aTripTakenInWholeIsFittedAgainAndOnlySlidesAbove70Percent() =
        test { phone ->
            val ends = listOf(LngLat(121.0, 14.65), LngLat(121.03, 14.55))
            val trip = framedTrip(ends, phone.map.size, above = 400.0)
            phone.follow.onAppMove(isFlight = true, trip)()
            val whole = cameraOn(trip, phone.map.size, 400.0, phone.map.camera())
            phone.map.put(whole.camera, above = 400.0)

            fun top() = phone.map.screenOf(ends.first()).y

            fun roomBelow() = TALL - phone.shown.shownDp - phone.map.screenOf(ends.last()).y
            phone.drag(byDp = -200f) {
                assertEquals(48f, top(), CLOSE)
                assertEquals(48f, roomBelow(), CLOSE)
            }
            phone.letGo()
            phone.drag(byDp = 360f)
            val zoom = phone.map.camera().zoom
            phone.drag(byDp = 200f) {
                assertEquals(zoom, phone.map.camera().zoom)
                // As far over the top of the map as over the sheet.
                assertEquals(top(), roomBelow(), CLOSE)
            }
        }

    @Test
    fun theGhostsPointIsTheOneKeptAndTheGhostStaysOnIt() =
        test { phone ->
            val marked = phone.map.middleAbove(480.0)
            phone.follow.inView.ghostAt = marked
            phone.drag(byDp = 20f)
            // Off the middle as the sheet was taken, it is caught up with in 250 ms.
            phone.frames(20)
            assertTrue(phone.isInTheMiddle(marked))
            phone.drag(byDp = 100f) { assertTrue(phone.isInTheMiddle(marked)) }
            assertEquals(marked, phone.follow.inView.ghostAt)
        }

    @Test
    fun aCardThatOpensMovesNothingAlsoAsItGlidesIn() =
        test { phone ->
            val card = phone.sheet(share = 0.75f)
            card.comeFrom(phone.first.shownDp)
            phone.show(card, level = 1)
            card.goTo()
            phone.frames()
            assertEquals(0, phone.map.moves)
            assertFalse(phone.follow.isMoving)
            // Then taken a little up, the map goes half as far from there.
            val was = phone.hereY()
            phone.drag(byDp = 20f)
            assertEquals(was - 10f, phone.hereY(), CLOSE)
        }

    @Test
    fun aRaisedCardThatClosesGivesTheMapBack() =
        test { phone ->
            phone.show(phone.sheet(), level = 1)
            val was = phone.hereY()
            phone.drag(byDp = 300f)
            phone.letGo()
            assertEquals(was - 150f, phone.hereY(), CLOSE)
            phone.show(phone.first, level = 0)
            phone.frames()
            assertEquals(was, phone.hereY(), CLOSE)
            assertFalse(phone.follow.isMoving)
        }

    @Test
    fun aRaisedCardGivesItsTripsSizeBackToo() =
        test { phone ->
            phone.show(phone.sheet(), level = 1)
            val ends = listOf(LngLat(121.0, 14.65), LngLat(121.03, 14.55))
            val trip = framedTrip(ends, phone.map.size, above = 400.0)
            phone.follow.onAppMove(isFlight = true, trip)()
            val whole = cameraOn(trip, phone.map.size, 400.0, phone.map.camera()).camera
            phone.map.put(whole, above = 400.0)
            phone.drag(byDp = 150f)
            phone.letGo()
            assertTrue(phone.map.camera().zoom < whole.zoom)
            phone.show(phone.first, level = 0)
            phone.frames()
            assertEquals(whole.zoom, phone.map.camera().zoom, absoluteTolerance = 1e-9)
        }

    @Test
    fun aCardLeftAtItsHeightMovesNothingAsItCloses() =
        test { phone ->
            phone.show(phone.sheet(share = 0.6f), level = 1)
            phone.show(phone.first, level = 0)
            phone.frames()
            assertEquals(0, phone.map.moves)
        }

    @Test
    fun aCardThatOpensOverARaisedOneMovesNothing() =
        test { phone ->
            phone.show(phone.sheet(), level = 1)
            phone.drag(byDp = 200f)
            phone.letGo()
            val moves = phone.map.moves
            phone.show(phone.sheet(), level = 2)
            phone.frames()
            // Nor does one of another kind in the first one's place.
            phone.show(phone.sheet(), level = 2)
            phone.frames()
            assertEquals(moves, phone.map.moves)
        }

    @Test
    fun withAnotherTripOnTheSheetTheLastOneIsNoLongerKeptWhole() =
        test { phone ->
            val card = phone.sheet()
            phone.show(card, level = 1, holds = "there")
            val ends = listOf(LngLat(121.0, 14.65), LngLat(121.03, 14.55))
            phone.follow.onAppMove(isFlight = false, framedTrip(ends, phone.map.size, 400.0))
            phone.show(card, level = 1, holds = "back")
            phone.drag(byDp = 100f)
            assertEquals(14.0, phone.map.camera().zoom)
        }

    @Test
    fun aFlightEndsBeforeTheSheetIsCaughtUpWith() =
        test { phone ->
            val onEnd = phone.follow.onAppMove(isFlight = true)
            phone.drag(byDp = 100f)
            assertEquals(0, phone.map.moves)
            val place = LngLat(121.05, 14.62)
            phone.map.put(MapCamera(place, zoom = 15.0), above = 400.0)
            onEnd()
            phone.frames()
            assertTrue(phone.isInTheMiddle(place))
        }

    /** One that has hardly set out may still show what it leaves in the middle. */
    @Test
    fun theAppMovesTheMapUntilItsLastMoveIsOver() =
        test { phone ->
            val onFirstEnd = phone.follow.onAppMove(isFlight = false)
            val onEnd = phone.follow.onAppMove(isFlight = false)
            onFirstEnd()
            assertTrue(phone.follow.isAppMoving)
            assertFalse(phone.follow.isInFlight)
            onEnd()
            assertFalse(phone.follow.isAppMoving)
        }

    @Test
    fun theEndOfAFlightThatAnotherTookOverFromIsNotItsOwn() =
        test { phone ->
            val onFirstEnd = phone.follow.onAppMove(isFlight = true)
            phone.follow.onAppMove(isFlight = true)
            onFirstEnd()
            phone.drag(byDp = 100f)
            assertEquals(0, phone.map.moves)
        }

    @Test
    fun aFingerOnTheMapHasItLetGoUntilTheSheetRests() =
        test { phone ->
            phone.drag(byDp = 100f)
            val moves = phone.map.moves
            phone.follow.onHand(hasMoved = false)
            phone.drag(byDp = 100f)
            phone.letGo()
            assertEquals(moves, phone.map.moves)
            phone.drag(byDp = -100f)
            assertTrue(phone.map.moves > moves)
        }

    @Test
    fun aFingerThatMovesTheMapLeavesTheGhostInTheMiddle() =
        test { phone ->
            phone.follow.inView.ghostAt = HERE
            phone.follow.onHand(hasMoved = true)
            assertNull(phone.follow.inView.ghostAt)
        }

    @Test
    fun withNoAnimationsTheMapMovesOnceAsTheSheetRests() =
        test { phone ->
            phone.follow.isStill = true
            phone.drag(byDp = 200f)
            phone.frames()
            assertEquals(0, phone.map.moves)
            val rests = mutableListOf<MapCamera>()
            phone.follow.onRest = { camera, _ -> rests += camera }
            phone.letGo()
            assertEquals(1, phone.map.moves)
            assertEquals(listOf(phone.map.camera()), rests)
            assertTrue(phone.isInTheMiddle(HERE))
        }

    @Test
    fun withTheCardAtTheSideNothingMovesTheMap() =
        test { phone ->
            phone.follow.show(null)
            phone.shown.dragBy(100f)
            phone.follow.onFrame()
            assertEquals(0, phone.map.moves)
        }
}
