package ph.para.app.locator

/** How the commuter's dot feels (locator-mood.ts). */
internal enum class DotMood { Neutral, Happy, Angry }

/** A face it wears for that. */
internal enum class DotFace(
    val mood: DotMood,
) {
    Glance(DotMood.Neutral),
    Curious(DotMood.Neutral),
    Surprised(DotMood.Neutral),
    Sleepy(DotMood.Neutral),
    Smile(DotMood.Happy),
    Hop(DotMood.Happy),
    Boing(DotMood.Happy),
    Glare(DotMood.Angry),
    Huff(DotMood.Angry),
}

/** So many taps this close together make it cross, for so long after the last of them. */
private const val ANGRY_TAPS = 3
private const val ANGRY_WITHIN_MS = 2_000L
private const val ANGRY_FOR_MS = 3_000L

/** How long it shows that it felt a tap. One in so many it takes badly, and never the first. */
private const val REACTS_FOR_MS = 2_500L
private const val ANGRY_ODDS = 4

private const val HAPPY_FOR_MS = 3_000L
private const val HAPPY_FROM_MPS = 1f
private const val SLEEPY_AFTER_MS = 5 * 60_000L

/** Slower than this, the phone stands still and only its reading moves. */
private const val STILL_BELOW_MPS = 0.5f

private const val SWINGS_EVERY_MS = 5_000L
private const val HAPPY_EVERY_MS = 2_500L

/** Its swings start over in another place with each tap. */
private const val SLOTS_A_TAP = 7919

private val neutralSwings =
    List(7) { DotFace.Glance } + DotFace.Curious + DotFace.Curious + DotFace.Surprised
private val happySwings = List(5) { DotFace.Smile } + List(4) { DotFace.Hop }

/** Left to itself: half neutral, nearly all the rest happy, and cross once in a while. */
private val swings = neutralSwings + neutralSwings + happySwings + happySwings + DotFace.Glare
private val happyFaces = listOf(DotFace.Smile, DotFace.Hop)

/**
 * What has happened to the dot. Times are in milliseconds on one clock.
 *
 * @property taps when it was tapped lately, the oldest first.
 * @property tapCount how often it was tapped since it came.
 * @property isTapTakenBadly how it takes the last tap.
 * @property arrivedAt when it came, or the map last came to it.
 * @property stillSince since when the commuter stands still. Null while they move.
 */
internal data class DotLife(
    val taps: List<Long> = emptyList(),
    val tapCount: Int = 0,
    val isTapTakenBadly: Boolean = false,
    val arrivedAt: Long? = null,
    val stillSince: Long? = null,
    val speedMps: Float = 0f,
) {
    /** When the last tap was. Each makes the dot react afresh. */
    val lastTapAt: Long?
        get() = taps.lastOrNull()

    /** @param roll a number drawn for this tap, from nought up to one. */
    fun tapped(
        now: Long,
        roll: Float,
    ): DotLife =
        copy(
            taps = taps.filter { now - it < ANGRY_WITHIN_MS + ANGRY_FOR_MS } + now,
            tapCount = tapCount + 1,
            isTapTakenBadly = tapCount > 0 && roll < 1f / ANGRY_ODDS,
        )

    fun arrived(now: Long): DotLife = copy(arrivedAt = now)

    fun moving(
        speedMps: Float,
        now: Long,
    ): DotLife =
        copy(
            speedMps = speedMps,
            stillSince = if (speedMps >= STILL_BELOW_MPS) null else stillSince ?: now,
        )

    /** The face it wears, the strongest feeling first. */
    fun faceAt(now: Long): DotFace =
        when {
            isInATemper(now) -> DotFace.Glare
            lastTapAt?.let { now - it < REACTS_FOR_MS } == true -> reaction()
            isGlad(now) -> pick(happyFaces, now / HAPPY_EVERY_MS)
            stillSince?.let { now - it >= SLEEPY_AFTER_MS } == true -> DotFace.Sleepy
            else -> pick(swings, now / SWINGS_EVERY_MS + tapCount * SLOTS_A_TAP)
        }

    private fun reaction() = if (isTapTakenBadly) DotFace.Huff else DotFace.Boing

    private fun isGlad(now: Long): Boolean =
        arrivedAt?.let { now - it < HAPPY_FOR_MS } == true || speedMps >= HAPPY_FROM_MPS

    private fun isInATemper(now: Long): Boolean =
        taps.windowed(ANGRY_TAPS).any { run ->
            run.last() - run.first() <= ANGRY_WITHIN_MS && now - run.last() < ANGRY_FOR_MS
        }
}

/** The same one all through a slot, and the next slot's no one can guess. The website's own sums. */
private fun <T> pick(
    from: List<T>,
    slot: Long,
): T {
    val mixed = (slot.toInt() xor MIX_FIRST) * MIX_THEN
    val picked = (mixed xor (mixed ushr MIX_SHIFT)).toUInt() % from.size.toUInt()
    return from[picked.toInt()]
}

private const val MIX_FIRST = 0x9e3779b9.toInt()
private const val MIX_THEN = 0x85ebca6b.toInt()
private const val MIX_SHIFT = 13
