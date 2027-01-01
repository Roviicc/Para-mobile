package ph.para.app.loader

import kotlin.test.Test
import kotlin.test.assertEquals

class LoaderPoseTest {
    @Test
    fun itsBodyIsHighestHalfwayThroughABob() {
        assertEquals(0f, LoaderPose.at(0f).bobDp, absoluteTolerance = 0.01f)
        assertEquals(-0.75f, LoaderPose.at(75f).bobDp, absoluteTolerance = 0.01f)
        assertEquals(-1.5f, LoaderPose.at(150f).bobDp, absoluteTolerance = 0.01f)
        assertEquals(-0.75f, LoaderPose.at(225f).bobDp, absoluteTolerance = 0.01f)
    }

    @Test
    fun itsThreeDrawingsTakeTurns() {
        val cuts = listOf(0f, 149f, 150f, 300f, 449f, 450f).map { LoaderPose.at(it).cut }
        assertEquals(listOf(0, 0, 1, 2, 2, 0), cuts)
    }

    @Test
    fun itEndsARoundWhereItBegan() {
        val end = LoaderPose.at(LOADER_ROUND_MS.toFloat())
        assertEquals(0f, end.bobDp, absoluteTolerance = 0.01f)
        assertEquals(LoaderPose.Still.cut, end.cut)
        assertEquals(0f, end.wheelDegrees, absoluteTolerance = 0.01f)
        assertEquals(0f, end.dashesDp, absoluteTolerance = 0.01f)
    }
}
