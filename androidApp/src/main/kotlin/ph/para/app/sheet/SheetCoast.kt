package ph.para.app.sheet

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign

/** A thrown sheet goes as far as the finger would have in this long, so twice as fast is twice as far. */
internal const val COAST_REACH_MS = 250

/** A coast's curve is a cube, so it starts at three times its average speed. */
private const val CUBE = 3

/** How much faster a coast starts than it is on average. */
internal const val COAST_STARTS_AT = CUBE

/** How long a coast takes that stops by itself. */
internal const val FREE_COAST_MS = CUBE * COAST_REACH_MS

/** Slower than this, in dp a millisecond, a sheet was put down and not thrown. */
private const val LEAST_THROW = 0.1f

private const val ONE_THIRD = 1f / CUBE

/** 1 − (1 − t)³: it leaves at the finger's speed and slows to rest, with no bounce. */
internal val CoastEasing: Easing = CubicBezierEasing(ONE_THIRD, 1f, 2 * ONE_THIRD, 1f)

/**
 * A finger letting a sheet go.
 *
 * @property velocity upwards, in dp a millisecond.
 * @property isStill asked for no animations: the sheet rests where the finger left it.
 * @property hasList a list in the sheet can take what is left of a throw past the top.
 */
internal class Release(
    val velocity: Float,
    val isStill: Boolean = false,
    val hasList: Boolean = false,
)

/** A move on a curve of its own. */
internal class Coast(
    val ms: Int,
    val easing: Easing,
)

/**
 * Where a sheet let go comes to rest, and how it gets there.
 *
 * @property coast null for the sheet's usual glide.
 * @property speedLeft how fast it still goes as it gets there, upwards in dp a millisecond, for the
 *   list in it to carry on with. Nought but for a throw past the top.
 */
internal class Landing(
    val rest: SheetRest,
    val coast: Coast? = null,
    val speedLeft: Float = 0f,
)

/**
 * Where a sheet with any rest goes when it is let go, as the website has it (sheet-coast.ts): on
 * from where the finger left it, at the finger's speed, to where that stops.
 */
internal fun landingAfter(
    shownDp: Float,
    release: Release,
    mapDp: Float,
    heights: SheetHeights,
): Landing {
    val velocity = release.velocity
    val isThrown = !release.isStill && abs(velocity) >= LEAST_THROW
    val reach = if (isThrown) velocity * COAST_REACH_MS else 0f
    val stopsAt = (shownDp + reach).coerceIn(heights.low, heights.full)
    val rest = restAt(stopsAt, mapDp, heights)
    val travel = rest.shownDp(mapDp, heights) - shownDp
    return when {
        rest == SheetRest.Full && reach > travel && release.hasList -> {
            pastTheTop(velocity, max(0f, travel), reach)
        }

        // Low draws it in against the finger, or it is there already: no speed to start with.
        reach == 0f || abs(travel) < 1 || sign(travel) != sign(velocity) -> {
            Landing(rest)
        }

        else -> {
            // Drawn on by Low past its own coast, a slow throw still takes no longer than a free one.
            val ms = min(FREE_COAST_MS.toFloat(), CUBE * abs(travel) / abs(velocity))
            Landing(rest, Coast(ms.roundToInt(), CoastEasing))
        }
    }
}

/** The coast cut short where the sheet reaches the top, still moving. */
private fun pastTheTop(
    velocity: Float,
    travel: Float,
    reach: Float,
): Landing {
    val share = 1 - (1 - travel / reach).pow(ONE_THIRD)
    val speedLeft = velocity * (1 - share).pow(2)
    if (travel < 1) return Landing(SheetRest.Full, speedLeft = speedLeft)
    val ms = (share * FREE_COAST_MS).roundToInt()
    return Landing(SheetRest.Full, Coast(ms, coastUntil(share)), speedLeft)
}

/** The first [share] of the coast's time, as a curve of its own. */
private fun coastUntil(share: Float): Easing {
    val end = 1 - (1 - share).pow(CUBE)
    return CubicBezierEasing(
        ONE_THIRD,
        share / end,
        2 * ONE_THIRD,
        (2 * share - share * share) / end,
    )
}
