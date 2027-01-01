package ph.para.shared.data

import kotlinx.coroutines.test.runTest
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

private const val TILES = OfflineMapFiles.TILES

class FolderOfflineMapStoreTest {
    private val parent = createTempDirectory("offline-maps").toFile()
    private val folder = File(parent, "offline-map")
    private val store = FolderOfflineMapStore(folder)
    private val bytes = ByteArray(300_000) { (it % 200).toByte() }
    private val december = mapOf("2026-12-18", fill = 'a')
    private val january = mapOf("2027-01-18", fill = 'b')

    private fun mapOf(
        day: String,
        fill: Char,
    ) = OfflineMap(
        file = "parapo-$day.pmtiles",
        bytes = bytes.size.toLong(),
        sha256 = "$fill".repeat(64),
        builtAt = Instant.parse("${day}T00:00:00Z"),
    )

    @AfterTest
    fun removeFolder() {
        parent.deleteRecursively()
    }

    private suspend fun keepWhole(map: OfflineMap) {
        store.write(map, TILES, at = 0, bytes)
        store.finish(map)
    }

    @Test
    fun aFileComesInPartsAndAddsUp() =
        runTest {
            assertEquals(0, store.length(december, TILES))
            store.write(december, TILES, at = 0, bytes.copyOf(100_000))
            store.write(december, TILES, at = 100_000, bytes.copyOfRange(100_000, bytes.size))
            assertEquals(december.bytes, store.length(december, TILES))
            val expected = MessageDigest.getInstance("SHA-256").digest(bytes)
            assertEquals(
                expected.joinToString("") { "%02x".format(it) },
                store.sha256(december, TILES),
            )
            // Written again from an earlier place, nothing is left after it.
            store.write(december, TILES, at = 10, ByteArray(5))
            assertEquals(15, store.length(december, TILES))
        }

    @Test
    fun onlyAMapThatIsFinishedIsKept() =
        runTest {
            assertNull(store.kept())
            store.write(december, TILES, at = 0, bytes)
            store.write(december, "letters/A,B/0-255.pbf", at = 0, ByteArray(10))
            assertNull(store.kept())
            store.finish(december)
            val kept = assertNotNull(FolderOfflineMapStore(folder).kept())
            assertEquals(december, kept.map)
            assertTrue(File(kept.folder, TILES).isFile)
            assertTrue(kept.storedBytes > december.bytes + 10)
        }

    @Test
    fun aMapThatLostAPartOfItsFileIsNotKept() =
        runTest {
            keepWhole(december)
            store.write(december, TILES, at = 50, ByteArray(0))
            assertNull(store.kept())
        }

    @Test
    fun theLastFinishedIsUsedWhateverItsDateAndTheOneBeforeGoesWhenItMay() =
        runTest {
            keepWhole(january)
            keepWhole(december)
            assertEquals(december, store.kept()?.map)
            assertEquals(2, folder.listFiles { it.isDirectory }?.size)
            store.removeReplaced()
            assertEquals(december, store.kept()?.map)
            assertEquals(1, folder.listFiles { it.isDirectory }?.size)
        }

    @Test
    fun aMapThatWasBegunIsRememberedUntilItIsFinished() =
        runTest {
            keepWhole(december)
            assertNull(store.started())
            store.start(january)
            store.write(january, TILES, at = 0, ByteArray(10))
            assertEquals(january, FolderOfflineMapStore(folder).started())
            assertEquals(december, store.kept()?.map)
            store.writeWhole(january, "tiles.etag", "a".toByteArray())
            assertEquals("a", store.readWhole(january, "tiles.etag")?.decodeToString())
            assertNull(store.readWhole(december, "tiles.etag"))
            keepWhole(january)
            assertNull(store.started())
        }

    @Test
    fun aMapHalfRemovedIsNeitherWholeNorStillComing() =
        runTest {
            store.start(december)
            keepWhole(december)
            // What is left when the phone stops just after the first files went.
            val its = File(folder, december.sha256)
            File(its, "started.json").delete()
            File(its, "map.json").delete()
            assertNull(store.kept())
            assertNull(store.started())
        }

    @Test
    fun aSmallFileCutShortIsNotThere() =
        runTest {
            val path = "letters/A,B/0-255.pbf"
            store.writeWhole(december, path, ByteArray(10))
            assertEquals(10, store.length(december, path))
            // A folder where it is written first makes the next write fail, as a full phone would.
            File(folder, "${december.sha256}/sprite/markers.json.$UNFINISHED").mkdirs()
            assertFailsWith<IOException> {
                store.writeWhole(december, "sprite/markers.json", ByteArray(10))
            }
            assertEquals(0, store.length(december, "sprite/markers.json"))
        }

    @Test
    fun whatCameOfAnOlderDownloadIsRemovedAndAWholeMapIsNot() =
        runTest {
            val february = mapOf("2027-02-18", fill = 'c')
            keepWhole(december)
            store.write(january, TILES, at = 0, ByteArray(10))
            store.write(february, TILES, at = 0, ByteArray(10))
            store.removeUnfinished(except = february)
            assertEquals(december, store.kept()?.map)
            assertEquals(0, store.length(january, TILES))
            assertEquals(10, store.length(february, TILES))
            store.removeAll()
            assertNull(store.kept())
            assertEquals(0, folder.listFiles { it.isDirectory }?.size)
        }

    @Test
    fun thePhonesRoomIsToldBeforeAnythingIsKept() = runTest { assertTrue(store.freeBytes() > 0) }
}
