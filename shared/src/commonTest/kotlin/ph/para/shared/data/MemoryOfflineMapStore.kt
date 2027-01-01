package ph.para.shared.data

import kotlinx.io.IOException

/** Keeps the maps for as long as a test runs. What a file adds up to is its length and last byte. */
internal class MemoryOfflineMapStore(
    var free: Long = Long.MAX_VALUE,
) : OfflineMapStore {
    val files = mutableMapOf<OfflineMap, MutableMap<String, ByteArray>>()
    val whole = mutableListOf<OfflineMap>()
    private val begun = mutableSetOf<OfflineMap>()
    var isFull = false
    var canFinish = true

    override suspend fun kept(): KeptOfflineMap? =
        whole.lastOrNull()?.let { KeptOfflineMap(it, "/${it.file}", it.bytes) }

    override suspend fun length(
        map: OfflineMap,
        path: String,
    ): Long = files[map]?.get(path)?.size?.toLong() ?: 0

    override suspend fun write(
        map: OfflineMap,
        path: String,
        at: Long,
        bytes: ByteArray,
    ) {
        if (isFull) throw IOException("No room")
        val its = files.getOrPut(map) { mutableMapOf() }
        its[path] = (its[path] ?: ByteArray(0)).copyOf(at.toInt()) + bytes
    }

    override suspend fun writeWhole(
        map: OfflineMap,
        path: String,
        bytes: ByteArray,
    ) = write(map, path, at = 0, bytes)

    override suspend fun readWhole(
        map: OfflineMap,
        path: String,
    ): ByteArray? = files[map]?.get(path)

    override suspend fun start(map: OfflineMap) {
        begun += map
    }

    /** As a build of the app that did not note it would have left a part. */
    fun forgetStarted() = begun.clear()

    override suspend fun started(): OfflineMap? = files.keys.find { it in begun && it !in whole }

    override suspend fun sha256(
        map: OfflineMap,
        path: String,
    ): String = sumOf(files.getValue(map).getValue(path))

    override suspend fun freeBytes(): Long = free

    override suspend fun finish(map: OfflineMap) {
        if (!canFinish) throw IOException("No room")
        whole -= map
        whole += map
    }

    override suspend fun removeReplaced() {
        val newest = kept()?.map
        whole.retainAll { it == newest }
        files.keys.retainAll { it == newest || it !in whole }
    }

    override suspend fun removeUnfinished(except: OfflineMap?) {
        files.keys.retainAll { it in whole || it == except }
    }

    override suspend fun removeAll() {
        whole.clear()
        files.clear()
    }

    companion object {
        /** Stands for a real checksum: every byte in its place counts. */
        fun sumOf(bytes: ByteArray): String =
            bytes
                .fold(7L) { sum, byte -> sum * 31 + byte }
                .toULong()
                .toString(radix = 16)
                .padStart(64, '0')
    }
}
