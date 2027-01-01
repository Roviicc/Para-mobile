package ph.para.app.offline

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import ph.para.app.Frames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** As long as Android waits for the second tap of a double tap. */
private val DOUBLE_TAP = 300.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class SecondTapTest {
    private val secondTap = SecondTap()
    private var removed = 0

    private fun tapRemove() = secondTap.guard { removed++ }

    @Test
    fun theSecondTapOfADoubleTapRemovesNothing() =
        runTest {
            launch(Frames(this)) { secondTap.pass() }
            tapRemove()
            advanceTimeBy(DOUBLE_TAP)
            tapRemove()
            assertEquals(0, removed)
        }

    /** The phone draws the question late, and hands over the tap it held back meanwhile. */
    @Test
    fun norDoesOneThatASlowPhoneHeldBack() =
        runTest {
            launch(Frames(this, each = 2.seconds)) { secondTap.pass() }
            advanceTimeBy(2.seconds + 1.milliseconds)
            tapRemove()
            assertEquals(0, removed)
        }

    @Test
    fun anAnswerThatTookItsTimeRemovesTheMap() =
        runTest {
            launch(Frames(this)) { secondTap.pass() }
            advanceTimeBy(1.seconds)
            tapRemove()
            assertEquals(1, removed)
        }
}
