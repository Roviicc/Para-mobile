package ph.para.app.sheet

/** The website reads a finger's speed over so long before its last move, so how it ended counts. */
private const val RECENT_MS = 50

/** Still for this long as it lifts, a finger put the sheet down and did not throw it. */
private const val PLACED_MS = 80

private class Moment(
    val ms: Long,
    val y: Float,
)

/** How fast a finger went as it lifted, as the website has it (`follow` in sheet-gesture.ts). */
internal class FingerSpeed {
    private val moves = ArrayDeque<Moment>()
    private var liftedMs = 0L

    fun start(
        ms: Long,
        y: Float,
    ) {
        moves.clear()
        move(ms, y)
    }

    /** @param y downwards, on something that does not move with the finger. */
    fun move(
        ms: Long,
        y: Float,
    ) {
        moves.addLast(Moment(ms, y))
        while (ms - moves.first().ms > RECENT_MS) moves.removeFirst()
        liftedMs = ms
    }

    /** It let go of nothing. */
    fun forget() = moves.clear()

    fun lift(ms: Long) {
        liftedMs = ms
    }

    /** In what [move] was given, a millisecond. */
    fun upwards(): Float {
        val first = moves.firstOrNull() ?: return 0f
        val last = moves.last()
        val isPlaced = liftedMs - last.ms > PLACED_MS || last.ms == first.ms
        return if (isPlaced) 0f else (first.y - last.y) / (last.ms - first.ms)
    }
}
