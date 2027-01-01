package ph.para.app.sheet

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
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

    private suspend fun follow(
        swipe: suspend ((Float) -> Unit) -> Unit,
        isStill: Boolean = false,
    ) = peek.follow(isStill, onBack = { backs++ }, swipe)

    private fun swipeTo(
        progress: Float,
        letGo: CompletableDeferred<Unit>,
    ): suspend ((Float) -> Unit) -> Unit =
        { onProgress ->
            onProgress(progress)
            letGo.await()
        }

    @Test
    fun itGoesWithTheFingerAndClosesOnlyAsThatLetsGo() =
        test {
            val letGo = CompletableDeferred<Unit>()
            val swipe =
                launch { follow(swipeTo(1f, letGo)) }
            delay(16.milliseconds)
            assertEquals(1f, peek.share())
            assertEquals(0, backs)
            letGo.complete(Unit)
            swipe.join()
            assertEquals(1, backs)
            // It closes as small as it was, and is whole when it is open again.
            assertEquals(1f, peek.share())
            peek.reset()
            assertEquals(0f, peek.share())
        }

    @Test
    fun givenUpItGoesBackAndClosesNothing() =
        test {
            val swipe =
                launch {
                    follow(swipeTo(0.5f, CompletableDeferred()))
                }
            delay(16.milliseconds)
            assertTrue(peek.share() > 0.5f)
            swipe.cancel()
            delay(48.milliseconds)
            assertTrue(peek.share() in 0.05f..0.7f)
            swipe.join()
            assertEquals(0f, peek.share())
            assertEquals(0, backs)
        }

    @Test
    fun anotherSwipeTakesOverFromOneThatIsGoingBack() =
        test {
            val first =
                launch {
                    follow(swipeTo(0.5f, CompletableDeferred()))
                }
            delay(16.milliseconds)
            first.cancel()
            delay(32.milliseconds)
            val second =
                launch {
                    follow(swipeTo(1f, CompletableDeferred()))
                }
            delay(500.milliseconds)
            assertEquals(1f, peek.share())
            second.cancelAndJoin()
            assertEquals(0, backs)
        }

    @Test
    fun aBackButtonClosesWithNoPeek() =
        test {
            follow({})
            assertEquals(0f, peek.share())
            assertEquals(1, backs)
        }

    @Test
    fun withNoAnimationsNothingPeeks() =
        test {
            val letGo = CompletableDeferred<Unit>()
            val swipe =
                launch { follow(swipeTo(1f, letGo), isStill = true) }
            delay(16.milliseconds)
            assertEquals(0f, peek.share())
            letGo.complete(Unit)
            swipe.join()
            assertEquals(1, backs)
        }
}
