package ph.para.shared.data

/**
 * An offline map that is whole and checked, ready to be drawn.
 *
 * @property folder the path of the folder it is in, which holds [OfflineMapFiles].
 * @property storedBytes how much of the phone's storage it takes, its letters and markers too.
 */
public data class KeptOfflineMap(
    val map: OfflineMap,
    val folder: String,
    val storedBytes: Long,
)

/** Where each part of an offline map is, in its folder. */
public object OfflineMapFiles {
    public const val TILES: String = "tiles.pmtiles"

    /** What the server called the tiles' file, to go on with that one and no other. */
    internal const val TILES_ETAG: String = "tiles.etag"

    /** The markers, as a style names them: without their ending. */
    public const val SPRITE: String = "sprite/markers"

    /** The letters, as a style names them. */
    public const val GLYPHS: String = "letters/{fontstack}/{range}.pbf"
}

/** The files that make up each map, whole or still coming. */
public interface OfflineMapParts {
    /** How much of one of a map's files has come, in bytes. Nought when none has. */
    public suspend fun length(
        map: OfflineMap,
        path: String,
    ): Long

    /** Adds to the end of one of a map's files, or starts it over with `at` nought. */
    public suspend fun write(
        map: OfflineMap,
        path: String,
        at: Long,
        bytes: ByteArray,
    )

    /** Keeps one of a map's small files. It is there whole or, cut short, not at all. */
    public suspend fun writeWhole(
        map: OfflineMap,
        path: String,
        bytes: ByteArray,
    )

    /** One of a map's small files, or null when there is none. */
    public suspend fun readWhole(
        map: OfflineMap,
        path: String,
    ): ByteArray?

    /** What one of a map's files adds up to, in lower-case hex. */
    public suspend fun sha256(
        map: OfflineMap,
        path: String,
    ): String
}

/**
 * Where offline maps are kept on the phone. Each app gives its own. A map that is still coming, or
 * was given up half way, is never the one that [kept] gives.
 */
public interface OfflineMapStore : OfflineMapParts {
    /** The last that was finished, or null while none is whole. */
    public suspend fun kept(): KeptOfflineMap?

    /** Notes that a map's download has begun, so that [started] gives it until it is finished. */
    public suspend fun start(map: OfflineMap)

    /** The map whose download was begun and is not finished, or null. */
    public suspend fun started(): OfflineMap?

    /** How much more the phone can hold, in bytes. */
    public suspend fun freeBytes(): Long

    /**
     * Calls a map whole, and the one that is kept from now on, whatever its date: the server may go
     * back to an earlier build. The one before it stays, as it may be on screen: [removeReplaced].
     */
    public suspend fun finish(map: OfflineMap)

    /** Removes every whole map but the one that is [kept]. */
    public suspend fun removeReplaced()

    /** Removes what came of every map that is not whole, but for this one. */
    public suspend fun removeUnfinished(except: OfflineMap?)

    /** Removes everything. */
    public suspend fun removeAll()
}
