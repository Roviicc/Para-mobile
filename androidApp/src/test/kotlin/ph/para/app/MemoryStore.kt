package ph.para.app

import ph.para.shared.data.KeptFile
import ph.para.shared.data.MapFileStore
import java.io.IOException
import kotlin.time.Instant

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

    override suspend fun markChecked(url: String) {
        files[url]?.let { files[url] = it.copy(checkedAt = checkedNow) }
    }

    companion object {
        /** The moment every copy is checked, in a test. */
        val checkedNow = Instant.parse("2027-01-04T02:00:00Z")
    }
}
