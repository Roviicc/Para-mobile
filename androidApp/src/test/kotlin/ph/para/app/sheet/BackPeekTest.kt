package ph.para.app.sheet

import androidx.activity.BackEventCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import ph.para.app.Frames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class BackPeekTest {
    private val peek = BackPeek()
    private var backs = 0

    private fun test(block: suspend CoroutineScope.() -> Unit) =
        TestScope().let { scope -> scope.runTest { launch(Frames(scope), block = block) } }

    private fun at(progress: Float) =
        BackEventCompat(touchX = 0f, touchY = 0f, progress, BackEventCompat.EDGE_LEFT)

    private fun swipeTo(
        progress: Float,
        letGo: CompletableDeferred<Unit>,
    ) = flow {
        emit(at(progress))
        letGo.await()
    }

    @Test
    fun itGoesWithTheFingerAndClosesOnlyAsThatLetsGo() =
        test {
            val letGo = CompletableDeferred<Unit>()
            val swipe = launch { peek.follow(swipeTo(1f, letGo), isStill = false) { backs++ } }
            delay(16.milliseconds)
            assertEquals(1f, peek.share())
            assertEquals(0, backs)
            letGo.complete(Unit)
            swipe.join()
            assertEquals(1, backs)
        }

    @Test
    fun givenUpItGoesBackAndClosesNothing() =
        test {
            val swipe =
                launch {
                    peek.follow(
                        swipeTo(0.5f, CompletableDeferred()),
                        isStill = false,
                    ) { backs++ }
                }
            delay(16.milliseconds)
            assertTrue(peek.share() > 0.5f)
            swipe.cancelAndJoin()
            assertEquals(0f, peek.share())
            assertEquals(0, backs)
        }

    @Test
    fun anotherSwipeTakesOverFromOneThatIsGoingBack() =
        test {
            val first =
                launch {
                    peek.follow(
                        swipeTo(0.5f, CompletableDeferred()),
                        isStill = false,
                    ) { backs++ }
                }
            delay(16.milliseconds)
            first.cancel()
            delay(32.milliseconds)
            val held =
                flow {
                    emit(at(1f))
                    awaitCancellation()
                }
            val second = launch { peek.follow(held, isStill = false) { backs++ } }
            delay(500.milliseconds)
            assertEquals(1f, peek.share())
            second.cancelAndJoin()
            assertEquals(0, backs)
        }

    @Test
    fun aBackButtonClosesWithNoPeek() =
        test {
            peek.follow(emptyFlow(), isStill = false) { backs++ }
            assertEquals(0f, peek.share())
            assertEquals(1, backs)
        }

    @Test
    fun withNoAnimationsNothingPeeks() =
        test {
            val letGo = CompletableDeferred<Unit>()
            val swipe = launch { peek.follow(swipeTo(1f, letGo), isStill = true) { backs++ } }
            delay(16.milliseconds)
            assertEquals(0f, peek.share())
            letGo.complete(Unit)
            swipe.join()
            assertEquals(1, backs)
        }
}
