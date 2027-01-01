package ph.para.shared.data

/** Keeps the copies for as long as a test runs. */
internal class MemoryFileStore(
    vararg kept: Pair<String, KeptFile>,
) : MapFileStore {
    val files = mutableMapOf(*kept)

    override suspend fun read(url: String): KeptFile? = files[url]

    override suspend fun write(
        url: String,
        file: KeptFile,
    ) {
        files[url] = file
    }
}
