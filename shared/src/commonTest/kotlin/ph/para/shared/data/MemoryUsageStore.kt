package ph.para.shared.data

import kotlinx.io.IOException

internal class MemoryUsageStore(
    var text: String? = null,
) : UsageStore {
    var isFull = false
    var writes = 0

    override suspend fun read(): String? = text

    override suspend fun write(text: String) {
        if (isFull) throw IOException("No room")
        writes++
        this.text = text
    }
}
