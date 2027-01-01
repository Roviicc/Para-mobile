package ph.para.shared.data

import kotlinx.io.IOException

internal class MemoryUsageStore(
    var text: String? = null,
) : UsageStore {
    var isFull = false
    var isUnreadable = false
    var onWrite: suspend () -> Unit = {}
    var writes = 0

    override suspend fun read(): String? {
        if (isUnreadable) throw IOException("Can't be read")
        return text
    }

    override suspend fun write(text: String) {
        if (isFull) throw IOException("No room")
        onWrite()
        writes++
        this.text = text
    }
}
