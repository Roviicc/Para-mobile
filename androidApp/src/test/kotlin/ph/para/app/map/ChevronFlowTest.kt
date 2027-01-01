package ph.para.app.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChevronFlowTest {
    private fun ChevronFlow.stepsOf(gapMs: Double): Int {
        start()
        return generateSequence { step(gapMs) }.takeWhile { it == Flowed.On }.count() + 1
    }

    @Test
    fun theyFlowForThreeSecondsAndRest() =
        // Fifteen a second, and one more where the sums fall just short.
        assertTrue(ChevronFlow().stepsOf(FLOW_STEP_MS) in 45..46)

    @Test
    fun theyFlowOnFromWhereTheyRest() {
        val flow = ChevronFlow()
        flow.stepsOf(FLOW_STEP_MS)
        val restedAt = flow.flowedMs
        flow.start()
        assertEquals(Flowed.On, flow.step(FLOW_STEP_MS))
        assertEquals(restedAt + FLOW_STEP_MS, flow.flowedMs, absoluteTolerance = 0.01)
    }

    @Test
    fun aLateStepIsNoLeap() {
        val flow = ChevronFlow()
        flow.start()
        flow.step(5000.0)
        assertEquals(2 * FLOW_STEP_MS, flow.flowedMs, absoluteTolerance = 0.01)
    }

    @Test
    fun onAPhoneThatCannotKeepUpTheyRest() {
        val flow = ChevronFlow()
        flow.start()
        repeat(6) { assertEquals(Flowed.On, flow.step(500.0), "step $it") }
        assertEquals(Flowed.TooSlowly, flow.step(500.0))
    }
}
