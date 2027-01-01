package ph.para.shared.data

import kotlinx.io.IOException

/** Keeps the copies for as long as a test runs. */
internal class MemoryFileStore(
    vararg kept: Pair<String, KeptFile>,
    private val isFull: Boolean = false,
) : MapFileStore {
    val files = mutableMapOf(*kept)
    val checked = mutableListOf<String>()

    override suspend fun read(url: String): KeptFile? = files[url]

    override suspend fun write(
        url: String,
        file: KeptFile,
    ) {
        if (isFull) throw IOException("No room")
        files[url] = file
    }

    override suspend fun markChecked(url: String) {
        checked += url
    }
}
