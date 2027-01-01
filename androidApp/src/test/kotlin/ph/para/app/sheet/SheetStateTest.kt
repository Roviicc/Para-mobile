package ph.para.app.sheet

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import ph.para.app.Frames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

private const val MAP = 800f

@OptIn(ExperimentalCoroutinesApi::class)
class SheetStateTest {
    private fun test(block: suspend TestScope.(SheetState) -> Unit) =
        TestScope().let { scope ->
            scope.runTest {
                val state = SheetState(SheetRest.Share(0.5f))
                launch(Frames(scope)) { block(state) }
            }
        }

    @Test
    fun itFirstStandsAtItsRestWithNoGlide() =
        test { state ->
            state.measure(MAP, contentDp = null)
            assertEquals(400f, state.shownDp)
        }

    @Test
    fun itFollowsAFingerNoFartherThanItsEnds() =
        test { state ->
            state.measure(MAP, contentDp = null)
            assertEquals(100f, state.dragBy(100f))
            assertEquals(300f, state.dragBy(1000f))
            assertTrue(state.isFull)
            state.dragBy(-2000f)
            assertEquals(LOW_DP, state.shownDp)
        }

    @Test
    fun itTellsOfEachMoveAsItIsMadeAndOfItsRest() =
        test { state ->
            state.measure(MAP, contentDp = null)
            assertTrue(state.isAtRest)
            val told = mutableListOf<Float>()
            var hasRested = false
            state.onMove = {
                told += state.shownDp
                hasRested = state.isAtRest
            }
            state.dragBy(200f)
            assertEquals(listOf(600f), told)
            assertTrue(state.isHeld)
            assertFalse(hasRested)
            state.letGo(Release(velocity = -1f))
            assertFalse(state.isHeld)
            assertTrue(hasRested)
            assertEquals(state.restingDp, told.last())
        }

    @Test
    fun letGoItRestsWhereItIsSaidTo() =
        test { state ->
            state.measure(MAP, contentDp = null)
            state.dragBy(200f)
            state.letGo(Release(velocity = 0f))
            assertEquals(SheetRest.Share(0.75f), state.rest)
            state.letGo(Release(velocity = -3f))
            assertEquals(SheetRest.Low, state.rest)
            assertEquals(LOW_DP, state.shownDp)
        }

    @Test
    fun aFingerCatchesItMidGlide() =
        test { state ->
            state.measure(MAP, contentDp = null)
            val glide = launch(Frames(this)) { state.goTo(SheetRest.Full) }
            delay(64.milliseconds)
            val caughtAt = state.shownDp
            assertTrue(caughtAt > 400f && caughtAt < MAP, "$caughtAt")
            state.dragBy(-10f)
            glide.join()
            assertEquals(caughtAt - 10f, state.shownDp, absoluteTolerance = 60f)
            state.letGo(Release(velocity = 0f))
            assertEquals(state.restingDp, state.shownDp)
        }

    @Test
    fun aThrownSheetCoastsUntilAFingerComesDown() =
        test { state ->
            state.measure(MAP, contentDp = null)
            val throwing = launch(Frames(this)) { state.letGo(Release(velocity = 1f)) }
            delay(64.milliseconds)
            assertTrue(state.isCoasting)
            state.hold()
            val caughtAt = state.shownDp
            throwing.join()
            assertFalse(state.isCoasting)
            assertTrue(caughtAt > 400f && caughtAt < 650f, "$caughtAt")
            assertEquals(caughtAt, state.shownDp)
        }

    @Test
    fun aThrowSaysWhereItGoesAndWhetherItGotThere() =
        test { state ->
            state.measure(MAP, contentDp = null)
            var landing: Landing? = null
            val throwing =
                async(Frames(this)) {
                    state.letGo(Release(velocity = 3f, listRoomDp = 900f)) { landing = it }
                }
            delay(32.milliseconds)
            assertEquals(750f, landing?.list?.dp)
            state.hold()
            assertFalse(throwing.await())
            assertTrue(state.letGo(Release(velocity = 3f)))
            assertTrue(state.isFull)
        }

    @Test
    fun aSheetInAnothersPlaceGlidesFromWhereThatOneStood() =
        test { state ->
            state.comeFrom(700f)
            state.measure(MAP, contentDp = null)
            assertEquals(700f, state.shownDp)
            state.goTo()
            assertEquals(400f, state.shownDp)
        }

    @Test
    fun aTapMidGlideSaysWhereItGoesAndNotTheGlideItTookOver() =
        test { state ->
            state.measure(MAP, contentDp = null)
            state.dragBy(-250f)
            val lettingGo = launch(Frames(this)) { state.letGo(Release(velocity = 0f)) }
            delay(16.milliseconds)
            state.goTo(SheetRest.Full)
            lettingGo.join()
            assertEquals(SheetRest.Full, state.rest)
            assertEquals(MAP, state.shownDp)
        }

    @Test
    fun aCaughtSheetIsCaughtUntilItMovesOn() =
        test { state ->
            state.measure(MAP, contentDp = null)
            val throwing = launch(Frames(this)) { state.letGo(Release(velocity = 1f)) }
            delay(64.milliseconds)
            state.catch()
            throwing.join()
            assertTrue(state.isCaught)
            state.letGo(Release(velocity = 0f))
            assertFalse(state.isCaught)
            assertEquals(state.restingDp, state.shownDp)
        }

    @Test
    fun aMapThatGrowsKeepsItsShare() =
        test { state ->
            state.measure(MAP, contentDp = null)
            state.measure(MAP * 2, contentDp = null)
            state.goTo()
            assertEquals(MAP, state.shownDp)
        }

    /** How often the hand feels it reach an end. */
    private suspend fun SheetState.ticksOf(moves: suspend SheetState.() -> Unit): Int =
        coroutineScope {
            var ticks = 0
            val felt =
                launch(start = CoroutineStart.UNDISPATCHED) { ends.reached.collect { ticks++ } }
            moves()
            yield()
            felt.cancel()
            ticks
        }

    @Test
    fun aFingerThatBringsItToAnEndFeelsThatOnce() =
        test { state ->
            state.measure(MAP, contentDp = null)
            val dragged =
                state.ticksOf {
                    dragBy(1000f)
                    yield()
                    // Trembling there, and then let go.
                    dragBy(-5f)
                    dragBy(5f)
                    yield()
                    letGo(Release(velocity = 0f))
                }
            assertEquals(1, dragged)
            val again =
                state.ticksOf {
                    dragBy(-50f)
                    dragBy(50f)
                }
            assertEquals(1, again)
            assertEquals(1, state.ticksOf { letGo(Release(velocity = -5f)) })
            assertEquals(LOW_DP, state.shownDp)
        }

    @Test
    fun noEndIsFeltWhereItRestsBetweenOrNoFingerMovesIt() =
        test { state ->
            state.measure(MAP, contentDp = null)
            val between =
                state.ticksOf {
                    dragBy(100f)
                    letGo(Release(velocity = 0f))
                }
            assertEquals(0, between)
            val byItself =
                state.ticksOf {
                    goTo(SheetRest.Full)
                    // Already there, a finger has nowhere to bring it.
                    dragBy(50f)
                }
            assertEquals(0, byItself)
        }

    @Test
    fun withNoAnimationsAnEndIsFeltToo() =
        test { state ->
            state.measure(MAP, contentDp = null)
            val ticks =
                state.ticksOf {
                    dragBy(-260f)
                    // Near Low, which draws it in.
                    assertTrue(shownDp > LOW_DP)
                    letGo(Release(velocity = 0f))
                }
            assertEquals(1, ticks)
        }

    /** A short sheet's middle rest is as tall as the sheet, and so an end by another name. */
    @Test
    fun aSheetThatStandsAtAnEndAlreadyIsNotBroughtThere() =
        test { state ->
            state.measure(MAP, contentDp = 300f)
            state.goTo()
            assertTrue(state.isFull)
            assertEquals(0, state.ticksOf { dragBy(40f) })
        }
}
