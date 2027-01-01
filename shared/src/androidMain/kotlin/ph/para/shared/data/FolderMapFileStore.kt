package ph.para.shared.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import kotlin.time.Instant

/** The name of a copy still being written. */
internal const val UNFINISHED = "unfinished"

/**
 * Keeps each published file in a folder on the phone, under a name made from its address.
 *
 * The ETag is the first line and the file's own text is the rest. In one file, neither can ever be
 * newer than the other. When it was last checked is the file's own date, for the same reason.
 *
 * @param folder the app's own, private to it. Made when the first file is kept. Nothing else may
 *   write in it, and only one store may use it at a time.
 */
public class FolderMapFileStore(
    private val folder: File,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : MapFileStore {
    private val writing = Mutex()

    override suspend fun read(url: String): KeptFile? =
        withContext(dispatcher) {
            val file = fileFor(url)
            if (!file.exists()) return@withContext null
            val kept = file.readText()
            // A file of the store's always has its first line, so one without it isn't a copy.
            if ('\n' !in kept) return@withContext null
            KeptFile(
                text = kept.substringAfter('\n'),
                etag = kept.substringBefore('\n').ifEmpty { null },
                // Nought is Java's word for a date it can't tell.
                checkedAt =
                    file
                        .lastModified()
                        .takeIf { it > 0 }
                        ?.let(Instant::fromEpochMilliseconds),
            )
        }

    override suspend fun write(
        url: String,
        file: KeptFile,
    ) {
        withContext(dispatcher) {
            writing.withLock {
                Files.createDirectories(folder.toPath())
                val unfinished = File(folder, UNFINISHED)
                try {
                    unfinished.outputStream().use { stream ->
                        stream.write("${file.etag.orEmpty()}\n${file.text}".toByteArray())
                        // On the disk before it takes the old copy's name, or a phone that loses
                        // power could be left with the name and no text.
                        stream.fd.sync()
                    }
                    Files.move(
                        unfinished.toPath(),
                        fileFor(url).toPath(),
                        StandardCopyOption.ATOMIC_MOVE,
                    )
                } finally {
                    // Still there only when the write failed, perhaps for want of the room it takes.
                    unfinished.delete()
                }
            }
        }
    }

    override suspend fun markChecked(url: String) {
        withContext(dispatcher) {
            writing.withLock {
                val file = fileFor(url)
                val isNoted = file.setLastModified(System.currentTimeMillis())
                if (!isNoted && file.exists()) throw IOException("A copy's date can't be changed")
            }
        }
    }

    /** An address has characters a file's name can't, and may be longer than one can. */
    private fun fileFor(url: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        return File(folder, digest.joinToString("") { "%02x".format(it) })
    }
}
