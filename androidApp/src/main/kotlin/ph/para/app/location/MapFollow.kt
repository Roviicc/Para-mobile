package ph.para.app.location

/** Where the map is with the commuter (the website's locator-rules.ts). */
enum class MapFollow {
    /** They moved it, or the app took it to something else. */
    Away,

    /** It stays on them, north up. */
    NorthUp,

    /** It stays on them, and turns the way the phone faces. */
    Facing,
    ;

    val isOnCommuter: Boolean
        get() = this != Away

    /** @param canTurn the phone says which way it faces. Without that the map only comes to them. */
    internal fun afterTap(canTurn: Boolean): MapFollow =
        if (this == NorthUp && canTurn) Facing else NorthUp
}
