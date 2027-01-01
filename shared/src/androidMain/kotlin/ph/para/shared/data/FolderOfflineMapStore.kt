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
            val (map, itsFolder) = whole().firstOrNull() ?: return@withContext null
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
            val unfinished = fileOf(map, UNFINISHED)
            unfinished.outputStream().use {
                it.write(map.toJson().toByteArray())
                it.fd.sync()
            }
            Files.move(
                unfinished.toPath(),
                fileOf(map, DESCRIPTION).toPath(),
                StandardCopyOption.ATOMIC_MOVE,
            )
        }
    }

    override suspend fun removeReplaced() {
        withContext(dispatcher) { whole().drop(1).forEach { (_, old) -> remove(old) } }
    }

    override suspend fun removeUnfinished(except: OfflineMap) {
        withContext(dispatcher) {
            val stay = whole().map { (_, whole) -> whole } + folderOf(except)
            folders().filter { it !in stay }.forEach(::remove)
        }
    }

    override suspend fun removeAll() {
        withContext(dispatcher) { folders().forEach(::remove) }
    }

    /** The whole maps, each with its folder, the newest first. */
    private fun whole(): List<Pair<OfflineMap, File>> =
        folders()
            .mapNotNull { its ->
                val description = File(its, DESCRIPTION).takeIf { it.isFile }?.readText()
                val map = description?.let(::keptOfflineMapOrNull)
                // One whose file is not as long as it was has lost a part of it since.
                map
                    ?.takeIf { fileOf(it, OfflineMapFiles.TILES).length() == it.bytes }
                    ?.let { it to its }
            }.sortedByDescending { (map, _) -> map.builtAt }

    private fun folders(): List<File> = folder.listFiles { it.isDirectory }.orEmpty().toList()

    /** Its description first, so that one half removed is no longer called whole. */
    private fun remove(itsFolder: File) {
        File(itsFolder, DESCRIPTION).delete()
        itsFolder.deleteRecursively()
    }

    private fun folderOf(map: OfflineMap) = File(folder, map.sha256)

    private fun fileOf(
        map: OfflineMap,
        path: String,
    ) = File(folderOf(map), path)
}
