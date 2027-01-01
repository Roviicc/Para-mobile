package ph.para.app.locator

/** Tells a pick from the way back to what was open before, which is none (dot-gaze.ts). */
internal class PickTrail(
    openNow: String?,
) {
    // What was picked before the dot came is not looked back at.
    private val open = ArrayDeque(listOfNotNull(openNow))

    /** Told what is open now. Returns whether it was just picked. */
    fun isPick(key: String?): Boolean {
        if (key == null) open.clear()
        if (key == null || key == open.lastOrNull()) return false
        val isBack = open.dropLast(1).lastOrNull() == key
        if (isBack) open.removeLast() else open.addLast(key)
        return !isBack
    }
}
