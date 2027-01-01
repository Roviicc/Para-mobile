package ph.para.app

import ph.para.shared.data.KeptFile
import ph.para.shared.data.MapFileStore
import java.io.IOException

/** The phone's storage, for a test. A full one keeps nothing. */
class MemoryStore(
    val files: MutableMap<String, KeptFile> = mutableMapOf(),
    private val isFull: Boolean = false,
) : MapFileStore {
    override suspend fun read(url: String): KeptFile? = files[url]

    override suspend fun write(
        url: String,
        file: KeptFile,
    ) {
        if (isFull) throw IOException("No space left on device")
        files[url] = file
    }
}
