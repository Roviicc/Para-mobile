package ph.para.shared.data

import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

private const val INDEX = PublishedMapAddresses.INDEX_URL
private val LINE = PublishedMapAddresses.lineUrl("a/direction?")

class FolderMapFileStoreTest {
    private val parent = createTempDirectory("kept-files").toFile()
    private val folder = File(parent, "published-map")
    private val store = FolderMapFileStore(folder)

    @AfterTest
    fun removeFolder() {
        parent.deleteRecursively()
    }

    @Test
    fun nothingIsKeptAtFirst() =
        runTest {
            assertNull(store.read(INDEX))
        }

    @Test
    fun aFileComesBackExactlyAsItWasKept() =
        runTest {
            val file = KeptFile("{\n  \"name\": \"Parañaque\"\r\n}\n", etag = "W/\"a1\"")
            store.write(INDEX, file)
            assertEquals(file, store.read(INDEX)?.copy(checkedAt = null))
        }

    @Test
    fun aFileWithNoETagComesBackWithNone() =
        runTest {
            val file = KeptFile("{}", etag = null)
            store.write(INDEX, file)
            assertEquals(file, store.read(INDEX)?.copy(checkedAt = null))
        }

    @Test
    fun eachAddressHasACopyOfItsOwn() =
        runTest {
            store.write(INDEX, KeptFile("index", etag = "1"))
            store.write(LINE, KeptFile("line", etag = "2"))
            assertEquals("index", store.read(INDEX)?.text)
            assertEquals("line", store.read(LINE)?.text)
        }

    @Test
    fun aNewCopyTakesTheOldOnesPlaceAndLeavesNothingBehind() =
        runTest {
            store.write(INDEX, KeptFile("a longer, older copy", etag = "1"))
            store.write(INDEX, KeptFile("new", etag = "2"))
            assertEquals(KeptFile("new", etag = "2"), store.read(INDEX)?.copy(checkedAt = null))
            assertEquals(1, folder.list()?.size)
        }

    @Test
    fun aCopyRemembersWhenItWasLastChecked() =
        runTest {
            store.write(INDEX, KeptFile("index", etag = "1"))
            val longAgo = Clock.System.now() - 20.days
            folder.listFiles()?.single()?.setLastModified(longAgo.toEpochMilliseconds())
            val before = assertNotNull(store.read(INDEX)?.checkedAt)
            assertTrue(Clock.System.now() - before >= 19.days)
            store.markChecked(INDEX)
            val after = assertNotNull(store.read(INDEX)?.checkedAt)
            assertTrue(Clock.System.now() - after < 1.days)
            assertEquals("index", store.read(INDEX)?.text)
            // One that is not kept has nothing to note.
            store.markChecked(LINE)
            assertNull(store.read(LINE))
        }

    @Test
    fun aCopyOutlivesTheAppThatKeptIt() =
        runTest {
            store.write(INDEX, KeptFile("index", etag = "1"))
            assertEquals("index", FolderMapFileStore(folder).read(INDEX)?.text)
        }

    @Test
    fun aWriteThatFailsLeavesTheCopyBeforeIt() =
        runTest {
            store.write(INDEX, KeptFile("old", etag = "1"))
            // A folder where the store writes first makes the write fail, as a full phone would.
            File(folder, UNFINISHED).mkdir()
            assertFailsWith<IOException> { store.write(INDEX, KeptFile("new", etag = "2")) }
            assertEquals("old", store.read(INDEX)?.text)
        }

    @Test
    fun aWriteCutShortBeforeIsWrittenOver() =
        runTest {
            store.write(INDEX, KeptFile("old", etag = "1"))
            File(folder, UNFINISHED).writeText("half a fi")
            assertEquals("old", store.read(INDEX)?.text)
            store.write(INDEX, KeptFile("new", etag = "2"))
            assertEquals("new", store.read(INDEX)?.text)
        }

    @Test
    fun filesKeptAtTheSameTimeDoNotMix() =
        runTest {
            val files =
                (1..50).associate { "address $it" to KeptFile("$it".repeat(20_000), etag = "$it") }
            files.map { (url, file) -> launch { store.write(url, file) } }.forEach { it.join() }
            assertEquals(files, files.mapValues { store.read(it.key)?.copy(checkedAt = null) })
        }

    @Test
    fun aFileThatIsNotTheStoresOwnIsNoCopy() =
        runTest {
            store.write(INDEX, KeptFile("index", etag = "1"))
            folder.listFiles()?.single()?.writeText("no first line")
            assertNull(store.read(INDEX))
        }
}
