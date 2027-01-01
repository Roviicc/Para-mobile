package ph.para.shared.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** A map's description, written last: a folder without one holds a map that is not whole. */
private const val DESCRIPTION = "map.json"

/** The same description, written first: a folder with this alone holds a map that is coming. */
private const val STARTED = "started.json"

/** Names the folder of the map that is kept: the last that was finished. */
private const val CURRENT = "current"
private const val READ_BYTES = 256 * 1024

/**
 * Keeps each offline map in a folder of its own, named by what its file adds up to.
 *
 * @param folder the app's own, private to it. Nothing else may write in it.
 */
public class FolderOfflineMapStore(
    private val folder: File,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : OfflineMapStore {
    override suspend fun kept(): KeptOfflineMap? =
        withContext(dispatcher) {
            val (map, itsFolder) = folder.currentMap() ?: return@withContext null
            val stored = itsFolder.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            KeptOfflineMap(map, itsFolder.path, stored)
        }

    override suspend fun length(
        map: OfflineMap,
        path: String,
    ): Long = withContext(dispatcher) { fileOf(map, path).length() }

    override suspend fun write(
        map: OfflineMap,
        path: String,
        at: Long,
        bytes: ByteArray,
    ) {
        withContext(dispatcher) {
            val file = fileOf(map, path)
            Files.createDirectories(file.parentFile?.toPath() ?: folder.toPath())
            RandomAccessFile(file, "rw").use {
                it.setLength(at)
                it.seek(at)
                it.write(bytes)
            }
        }
    }

    override suspend fun writeWhole(
        map: OfflineMap,
        path: String,
        bytes: ByteArray,
    ) {
        withContext(dispatcher) { fileOf(map, path).writeWhole(bytes) }
    }

    override suspend fun readWhole(
        map: OfflineMap,
        path: String,
    ): ByteArray? = withContext(dispatcher) { fileOf(map, path).takeIf { it.isFile }?.readBytes() }

    override suspend fun start(map: OfflineMap): Unit =
        writeWhole(map, STARTED, map.toJson().toByteArray())

    override suspend fun started(): OfflineMap? =
        withContext(dispatcher) {
            folder
                .folders()
                .filterNot { File(it, DESCRIPTION).isFile }
                .firstNotNullOfOrNull { its ->
                    File(
                        its,
                        STARTED,
                    ).takeIf { it.isFile }?.let { keptOfflineMapOrNull(it.readText()) }
                }
        }

    override suspend fun sha256(
        map: OfflineMap,
        path: String,
    ): String =
        withContext(dispatcher) {
            val digest = MessageDigest.getInstance("SHA-256")
            fileOf(map, path).inputStream().use { stream ->
                val read = ByteArray(READ_BYTES)
                generateSequence { stream.read(read).takeIf { it >= 0 } }
                    .forEach { digest.update(read, 0, it) }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }

    override suspend fun freeBytes(): Long =
        withContext(dispatcher) {
            Files.createDirectories(folder.toPath())
            folder.usableSpace
        }

    override suspend fun finish(map: OfflineMap) {
        withContext(dispatcher) {
            // On the disk before it is called whole, or a phone that loses power could be left
            // with the word and not the map.
            RandomAccessFile(fileOf(map, OfflineMapFiles.TILES), "rw").use { it.fd.sync() }
            fileOf(map, DESCRIPTION).writeWhole(map.toJson().toByteArray())
            File(folder, CURRENT).writeWhole(map.sha256.toByteArray())
        }
    }

    override suspend fun removeReplaced() {
        withContext(dispatcher) {
            val current = folder.currentMap() ?: return@withContext
            (folder.wholeMaps() - current).forEach { (_, replaced) -> replaced.removeMap() }
        }
    }

    override suspend fun removeUnfinished(except: OfflineMap?) {
        withContext(dispatcher) {
            val stay =
                folder.wholeMaps().map { (_, whole) -> whole } +
                    listOfNotNull(except?.let { File(folder, it.sha256) })
            folder.folders().filter { it !in stay }.forEach { it.removeMap() }
        }
    }

    override suspend fun removeAll() {
        withContext(dispatcher) { folder.folders().forEach { it.removeMap() } }
    }

    private fun fileOf(
        map: OfflineMap,
        path: String,
    ) = File(File(folder, map.sha256), path)
}

private fun File.folders(): List<File> = listFiles { it.isDirectory }.orEmpty().toList()

/** The whole maps in a store's folder, each with the folder of its own. */
private fun File.wholeMaps(): List<Pair<OfflineMap, File>> =
    folders()
        .mapNotNull { its ->
            File(its, DESCRIPTION)
                .takeIf { it.isFile }
                ?.let { keptOfflineMapOrNull(it.readText()) }
                // One whose file is not as long as it was has lost a part of it since.
                ?.takeIf { File(its, OfflineMapFiles.TILES).length() == it.bytes }
                ?.let { it to its }
        }

private fun File.currentMap(): Pair<OfflineMap, File>? {
    val named = File(this, CURRENT).takeIf { it.isFile }?.readText()
    return wholeMaps().find { (_, its) -> its.name == named }
}

/** Under another name until it is on the disk, so that a file by this name is never half of one. */
internal fun File.writeWhole(bytes: ByteArray) {
    Files.createDirectories(
        requireNotNull(parentFile) { "A file of a map is in a folder" }.toPath(),
    )
    if (bytes.isEmpty()) {
        // Nothing of it can be lost, and there are hundreds.
        outputStream().close()
        return
    }
    val unfinished = File(parentFile, "$name.$UNFINISHED")
    unfinished.outputStream().use {
        it.write(bytes)
        it.fd.sync()
    }
    Files.move(unfinished.toPath(), toPath(), StandardCopyOption.ATOMIC_MOVE)
}

/**
 * Removes a map's folder, the two files that speak for it first, so that one half removed is taken
 * neither for a whole map nor for one still coming.
 */
private fun File.removeMap() {
    File(this, STARTED).delete()
    File(this, DESCRIPTION).delete()
    deleteRecursively()
}
