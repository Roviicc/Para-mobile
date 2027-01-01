package ph.para.shared.data

import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FileUsageStoreTest {
    private val parent = createTempDirectory("usage").toFile()
    private val file = File(parent, "usage/counts.json")

    @AfterTest
    fun removeFolder() {
        parent.deleteRecursively()
    }

    @Test
    fun whatWasWrittenLastIsKeptAndNothingBesideIt() =
        runTest {
            val store = FileUsageStore(file)
            assertNull(store.read())
            store.write("one")
            store.write("two")
            assertEquals("two", FileUsageStore(file).read())
            assertEquals(listOf(file), file.parentFile?.listFiles()?.toList())
        }
}
