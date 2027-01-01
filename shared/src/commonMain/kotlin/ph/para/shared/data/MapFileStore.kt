package ph.para.shared.data

import kotlin.time.Instant

/**
 * A published file kept on the phone.
 *
 * @property etag what the server called this version of it, to be sent back exactly as it came.
 * @property checkedAt when the server last said this is its newest. Null when that is not known.
 */
public data class KeptFile(
    val text: String,
    val etag: String?,
    val checkedAt: Instant? = null,
)

/**
 * Where the last good copies of the published files are kept. Each app gives its own.
 *
 * A read that fails counts as no copy, and a write that fails keeps none. Neither stops the map.
 */
public interface MapFileStore {
    /** The copy kept for this address, or null when there is none. */
    public suspend fun read(url: String): KeptFile?

    /**
     * Keeps this copy, in place of any before, as checked now. A write cut short must leave the one
     * before it.
     */
    public suspend fun write(
        url: String,
        file: KeptFile,
    )

    /** Notes that the server said just now that the copy kept is still its newest. */
    public suspend fun markChecked(url: String)
}
