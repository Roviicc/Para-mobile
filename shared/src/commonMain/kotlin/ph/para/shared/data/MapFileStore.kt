package ph.para.shared.data

/**
 * A published file kept on the phone.
 *
 * @property etag what the server called this version of it, to be sent back exactly as it came.
 */
public data class KeptFile(
    val text: String,
    val etag: String?,
)

/**
 * Where the last good copies of the published files are kept. Each app gives its own.
 *
 * A read that fails counts as no copy, and a write that fails keeps none. Neither stops the map.
 */
public interface MapFileStore {
    /** The copy kept for this address, or null when there is none. */
    public suspend fun read(url: String): KeptFile?

    /** Keeps this copy, in place of any before. A write cut short must leave the one before it. */
    public suspend fun write(
        url: String,
        file: KeptFile,
    )
}
