package ph.para.app.locator

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import ph.para.app.design.CssEasings

/** A point of a move: at [at] of its time, from nought to one, it has these values. */
internal class Key(
    val at: Float,
    vararg val values: Float,
)

/** CSS's keyframes: each stretch between two of them is eased by itself. */
internal class Keyframes(
    val ms: Int,
    private val easing: Easing,
    private vararg val keys: Key,
) {
    /** The values [now] milliseconds in, over and over. */
    fun repeating(now: Float): FloatArray = at(now % ms / ms)

    /** The values [now] milliseconds in, and null once it has played. */
    fun once(now: Float): FloatArray? = if (now < ms) at(now / ms) else null

    private fun at(share: Float): FloatArray {
        val next = keys.indexOfFirst { it.at >= share }.coerceAtLeast(1)
        val (from, to) = keys[next - 1] to keys[next]
        val part = ((share - from.at) / (to.at - from.at)).coerceIn(0f, 1f)
        val eased = easing.transform(part)
        return FloatArray(from.values.size) { from.values[it].towards(to.values[it], eased) }
    }
}

private fun Float.towards(
    to: Float,
    share: Float,
) = this + (to - this) * share

/** How the whole dot is moved and shaped: across and down in dp, and its two sizes. */
internal class Body(
    val x: Float = 0f,
    val y: Float = 0f,
    val wide: Float = 1f,
    val tall: Float = 1f,
)

/** An eye's shape. */
internal enum class EyeShape { Oval, Arch, Slant }

/** One eye's size, against the one it is drawn at. */
internal class EyeSize(
    val wide: Float = 1f,
    val tall: Float = 1f,
) {
    fun towards(
        to: EyeSize,
        share: Float,
    ) = EyeSize(wide.towards(to.wide, share), tall.towards(to.tall, share))
}

/**
 * A face's eyes, in the dp of a dot 24 across.
 *
 * @property x where they look, from the middle.
 */
internal class Eyes(
    val x: Float,
    val y: Float,
    val shape: EyeShape,
    val first: EyeSize = EyeSize(),
    val second: EyeSize = first,
) {
    /** Part of the way to another look, in that one's shape. */
    fun towards(
        to: Eyes,
        share: Float,
    ) = Eyes(
        x = x.towards(to.x, share),
        y = y.towards(to.y, share),
        shape = to.shape,
        first = first.towards(to.first, share),
        second = second.towards(to.second, share),
    )
}

private const val BREATHES_TO = 1.15f
private const val HALFWAY = 0.5f

private fun breath(ms: Int) =
    Keyframes(ms, CssEasings.easeInOut, Key(0f, 1f), Key(HALFWAY, BREATHES_TO), Key(1f, 1f))

private val calmBreath = breath(2_000)
private val happyBreath = breath(1_400)
private val sleepyBreath = breath(4_000)

private val hop =
    Keyframes(900, CssEasings.easeInOut, Key(0f, 0f), Key(0.4f, -3f), Key(0.6f, -3f), Key(1f, 0f))

private val shake =
    Keyframes(
        450,
        CssEasings.easeInOut,
        Key(0f, 0f),
        Key(0.2f, -1.5f),
        Key(0.4f, 1.5f),
        Key(0.6f, -1.5f),
        Key(0.8f, 1.5f),
        Key(1f, 0f),
    )

/** Down, and its two sizes. */
private val boing =
    Keyframes(
        750,
        CubicBezierEasing(0.3f, 0.7f, 0.4f, 1f),
        Key(0f, 0f, 1f, 1f),
        Key(0.14f, 1f, 1.18f, 0.82f),
        Key(0.4f, -6f, 0.9f, 1.12f),
        Key(0.64f, 0f, 1.1f, 0.9f),
        Key(0.8f, -1f, 0.97f, 1.03f),
        Key(1f, 0f, 1f, 1f),
    )

/** Across, and its size. */
private val huff =
    Keyframes(
        850,
        CssEasings.easeInOut,
        Key(0f, 0f, 1f),
        Key(0.16f, 0f, 1.2f),
        Key(0.3f, -1.8f, 1.18f),
        Key(0.44f, 1.8f, 1.14f),
        Key(0.58f, -1.4f, 1.1f),
        Key(0.72f, 1f, 1.05f),
        Key(1f, 0f, 1f),
    )

/** The glance's eyes, drawn 4 to the right of the middle, dart about and rest. */
private val glance =
    Keyframes(
        11_000,
        CssEasings.easeInOut,
        Key(0f, 4f, 0f),
        Key(0.12f, 4f, 0f),
        Key(0.15f, -2f, 0f),
        Key(0.26f, -2f, 0f),
        Key(0.29f, 0f, -2f),
        Key(0.36f, 0f, -2f),
        Key(0.39f, 4f, 0f),
        Key(0.5f, 4f, 0f),
        Key(0.53f, 1f, 3f),
        Key(0.6f, 1f, 3f),
        Key(0.63f, -3f, 1f),
        Key(0.74f, -3f, 1f),
        Key(0.77f, 2f, -1f),
        Key(0.86f, 2f, -1f),
        Key(0.89f, 4f, 0f),
        Key(1f, 4f, 0f),
    )

/** Every other face's look about, a smaller round. */
private val look =
    Keyframes(
        9_000,
        CssEasings.easeInOut,
        Key(0f, 0f, 0f),
        Key(0.14f, 0f, 0f),
        Key(0.17f, 2.5f, 0f),
        Key(0.3f, 2.5f, 0f),
        Key(0.33f, -2.5f, 0f),
        Key(0.44f, -2.5f, 0f),
        Key(0.47f, 0f, -2f),
        Key(0.58f, 0f, -2f),
        Key(0.61f, 0f, 1.5f),
        Key(0.72f, 0f, 1.5f),
        Key(0.75f, -2f, -1f),
        Key(0.86f, -2f, -1f),
        Key(0.89f, 0f, 0f),
        Key(1f, 0f, 0f),
    )

private val blink =
    Keyframes(
        5_300,
        CssEasings.easeInOut,
        Key(0f, 1f),
        Key(0.92f, 1f),
        Key(0.95f, 0.1f),
        Key(1f, 1f),
    )

private val doze =
    Keyframes(
        4_000,
        CssEasings.easeInOut,
        Key(0f, 0.3f),
        Key(0.7f, 0.3f),
        Key(0.8f, 0.08f),
        Key(0.9f, 0.08f),
        Key(1f, 0.3f),
    )

private const val SHAKES_FOR_MS = 900

/** Where a face has its eyes, and how big, against the ones that look straight out. */
private const val GLANCE_RIGHT = 4f
private const val CURIOUS_UP = 2f
private const val SLEEPY_DOWN = 1.5f
private const val CROSS_DOWN = 0.5f
private val curiousEye = EyeSize(1.25f, 1.25f)
private val surprisedEye = EyeSize(1.4f, 1.15f)
private val sleepyEye = EyeSize(tall = 0.3f)
private val crossEye = EyeSize(tall = 0.8f)

/**
 * How the dot stands at a moment (locator.css).
 *
 * @param ms on the dot's own clock, by which it breathes.
 * @param wornMs since the face came, by which it hops, shakes and takes a tap.
 */
internal fun DotFace.bodyAt(
    ms: Float,
    wornMs: Float,
): Body =
    when (this) {
        DotFace.Hop -> {
            Body(y = hop.repeating(wornMs)[0])
        }

        DotFace.Glare -> {
            if (wornMs < SHAKES_FOR_MS) Body(x = shake.repeating(wornMs)[0]) else Body()
        }

        // It breathes again from the moment it has settled.
        DotFace.Boing -> {
            boing.once(wornMs)?.let { (down, wide, tall) ->
                Body(y = down, wide = wide, tall = tall)
            }
                ?: breathing(wornMs - boing.ms)
        }

        DotFace.Huff -> {
            huff.once(wornMs)?.let { (across, size) -> Body(across * size, 0f, size, size) }
                ?: breathing(wornMs - huff.ms)
        }

        DotFace.Glance, DotFace.Curious, DotFace.Surprised, DotFace.Sleepy, DotFace.Smile -> {
            breathing(ms)
        }
    }

private fun DotFace.breathing(ms: Float): Body {
    val breath =
        when {
            this == DotFace.Sleepy -> sleepyBreath
            mood == DotMood.Happy -> happyBreath
            else -> calmBreath
        }
    return breath.repeating(ms)[0].let { Body(wide = it, tall = it) }
}

/**
 * Its eyes at a moment.
 *
 * @param ms on the dot's own clock, which its looking about goes by whatever face it wears.
 * @param isLooking it looks at something, and not about.
 */
internal fun DotFace.eyesAt(
    ms: Float,
    isLooking: Boolean,
): Eyes {
    val isFixed = isLooking || this == DotFace.Sleepy || mood == DotMood.Angry
    val (x, y) =
        when {
            isFixed -> floatArrayOf(0f, 0f)
            this == DotFace.Glance -> glance.repeating(ms)
            else -> look.repeating(ms)
        }
    return when (this) {
        DotFace.Glance -> {
            Eyes(x, y, EyeShape.Oval, EyeSize(tall = blink.repeating(ms)[0]))
        }

        DotFace.Sleepy -> {
            Eyes(
                x,
                y + SLEEPY_DOWN,
                EyeShape.Oval,
                EyeSize(tall = doze.repeating(ms)[0]),
            )
        }

        else -> {
            withPlaceOf(x, y)
        }
    }
}

/** Held still, each face is there, and nothing of it moves. */
internal fun DotFace.stillEyes(isLooking: Boolean): Eyes =
    when (this) {
        DotFace.Glance -> Eyes(if (isLooking) 0f else GLANCE_RIGHT, 0f, EyeShape.Oval)
        DotFace.Sleepy -> Eyes(0f, SLEEPY_DOWN, EyeShape.Oval, sleepyEye)
        else -> withPlaceOf(0f, 0f)
    }

private fun DotFace.withPlaceOf(
    x: Float,
    y: Float,
): Eyes =
    when (this) {
        DotFace.Glance, DotFace.Sleepy -> Eyes(x, y, EyeShape.Oval)
        DotFace.Curious -> Eyes(x, y - CURIOUS_UP, EyeShape.Oval, second = curiousEye)
        DotFace.Surprised -> Eyes(x, y - 1, EyeShape.Oval, surprisedEye)
        DotFace.Smile, DotFace.Hop, DotFace.Boing -> Eyes(x, y + 1, EyeShape.Arch)
        DotFace.Glare, DotFace.Huff -> Eyes(x, y + CROSS_DOWN, EyeShape.Slant, crossEye)
    }
