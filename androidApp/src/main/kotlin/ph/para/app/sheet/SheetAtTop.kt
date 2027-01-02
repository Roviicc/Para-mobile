package ph.para.app.sheet

/** The handle and the round corners go over the last of the way to the screen's top, in dp (sheet-at-top.ts). */
private const val FADES_OVER_DP = 64f

/** Nearer than this, in dp, a sheet is at the top. */
private const val THERE_DP = 0.5f

/** The handle's block over what a sheet holds. */
internal const val HANDLE_DP = 23f

/** What stands between the status bar and the first thing in a sheet at the top, its handle gone. */
private const val TOP_GAP_DP = 12f

/** How far what a sheet holds may move up into the handle's place. It is as much taller. */
internal const val HANDLE_ROOM_DP = HANDLE_DP - TOP_GAP_DP

/**
 * How near the screen's top a sheet stands: nought until its handle begins to fade, and one there.
 *
 * @param topDp how far its top is below the screen's. Null for one that never comes up to that.
 * @param isStill asked for no animations: it is at the top or it is not.
 */
internal fun nearTop(
    topDp: Float?,
    isStill: Boolean,
): Float =
    when {
        topDp == null -> 0f
        topDp <= THERE_DP -> 1f
        isStill -> 0f
        else -> (1 - topDp / FADES_OVER_DP).coerceAtLeast(0f)
    }

/** How far down what the sheet holds stands, to be clear of the status bar at the top. */
internal fun movedDownDp(
    near: Float,
    statusBarDp: Float,
): Float = near * (statusBarDp - HANDLE_ROOM_DP)
